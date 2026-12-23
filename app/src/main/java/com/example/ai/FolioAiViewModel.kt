package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FileCategory
import com.example.data.db.VaultFileEntity
import com.example.data.isTextPreviewable
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File

private const val TAG = "FolioAiViewModel"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_PDF_BYTES = 16 * 1024 * 1024L
private const val MAX_TEXT_CHARS = 48_000

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiChatMessage(
    val isUser: Boolean,
    val text: String,
)

data class TagSuggestion(
    val summary: String,
    val suggestedTags: List<String>,
    val suggestedNotes: String,
)

sealed interface AiChatUiState {
    data object Idle : AiChatUiState
    data object Loading : AiChatUiState
    data class Streaming(val partialText: String) : AiChatUiState
    data object Ready : AiChatUiState
    data class Error(val message: String) : AiChatUiState
}

sealed interface AutoTagUiState {
    data object Idle : AutoTagUiState
    data object Loading : AutoTagUiState
    data class Success(val suggestion: TagSuggestion) : AutoTagUiState
    data class Error(val message: String) : AutoTagUiState
}

class FolioAiViewModel : ViewModel() {

    private val assistantSystemInstruction = content {
        text(
            "You are Folio Assistant, a concise, accurate document helper embedded inside " +
                "the user's private Android file vault. Base every answer strictly on the " +
                "attached file content and metadata. Format responses cleanly with short " +
                "paragraphs and concise bullet points when helpful. If the attached file " +
                "does not contain the requested information, say so plainly.",
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = assistantSystemInstruction,
        )

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val autoTagSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(
                description = "A concise 1-2 sentence summary of the document",
            ),
            "suggestedTags" to Schema.array(
                items = Schema.string(description = "Short lowercase 1-2 word tag"),
                description = "Between 3 and 6 relevant lowercase organization tags",
            ),
            "suggestedNotes" to Schema.string(
                description = "Brief actionable key details or notes to attach to this file",
            ),
        ),
    )

    private fun createAutoTagModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = autoTagSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "Analyze the attached document carefully and return structured metadata " +
                        "to organize it in a personal file vault.",
                )
            },
        )

    private val primaryAutoTagModel by lazy {
        createAutoTagModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackAutoTagModel by lazy {
        createAutoTagModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private var activeFileId: Long? = null
    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _chatState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val chatState: StateFlow<AiChatUiState> = _chatState.asStateFlow()

    private val _autoTagState = MutableStateFlow<AutoTagUiState>(AutoTagUiState.Idle)
    val autoTagState: StateFlow<AutoTagUiState> = _autoTagState.asStateFlow()

    fun prepareForFile(file: VaultFileEntity) {
        if (activeFileId != file.id) {
            activeFileId = file.id
            _messages.value = emptyList()
            _chatState.value = AiChatUiState.Idle
            _autoTagState.value = AutoTagUiState.Idle
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun askAboutFile(
        file: VaultFileEntity,
        physicalFile: File,
        userPrompt: String,
    ) {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty()) return
        prepareForFile(file)

        _messages.value = _messages.value + AiChatMessage(isUser = true, text = trimmed)
        _chatState.value = AiChatUiState.Loading

        viewModelScope.launch {
            try {
                val requestContent = buildDocumentContent(
                    file = file,
                    physicalFile = physicalFile,
                    prompt = buildConversationPrompt(trimmed),
                )

                val fullText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                    _chatState.value = AiChatUiState.Loading
                    val buffer = StringBuilder()
                    model.generateContentStream(requestContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _chatState.value = AiChatUiState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString()
                }

                if (fullText.isNotBlank()) {
                    _messages.value = _messages.value + AiChatMessage(isUser = false, text = fullText.trim())
                    _chatState.value = AiChatUiState.Ready
                } else {
                    _chatState.value = AiChatUiState.Error("Gemini returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Document AI request timed out after fallback", e)
                _chatState.value = AiChatUiState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Document AI request failed", e)
                _chatState.value = AiChatUiState.Error(
                    e.localizedMessage ?: "Failed to analyze this file.",
                )
            }
        }
    }

    fun generateTagSuggestions(
        file: VaultFileEntity,
        physicalFile: File,
    ) {
        prepareForFile(file)
        _autoTagState.value = AutoTagUiState.Loading

        viewModelScope.launch {
            try {
                val requestContent = buildDocumentContent(
                    file = file,
                    physicalFile = physicalFile,
                    prompt = "Summarize this file in 1-2 sentences, suggest 3 to 6 concise lowercase " +
                        "tags for organizing it, and write short useful notes capturing key dates, " +
                        "topics, or action items.",
                )

                val jsonString = runWithFallback(primaryAutoTagModel, fallbackAutoTagModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(requestContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString()
                }

                if (jsonString.isBlank()) {
                    _autoTagState.value = AutoTagUiState.Error("Gemini returned empty suggestions.")
                    return@launch
                }

                val json = JSONObject(jsonString)
                val summary = json.optString("summary").trim()
                val notes = json.optString("suggestedNotes").trim()
                val tagsArray = json.optJSONArray("suggestedTags")
                val tags = buildList {
                    if (tagsArray != null) {
                        for (i in 0 until tagsArray.length()) {
                            val t = tagsArray.optString(i).trim().lowercase()
                            if (t.isNotEmpty()) add(t)
                        }
                    }
                }.distinct().take(6)

                _autoTagState.value = AutoTagUiState.Success(
                    TagSuggestion(
                        summary = summary,
                        suggestedTags = tags,
                        suggestedNotes = notes,
                    ),
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Auto-tag generation timed out after fallback", e)
                _autoTagState.value = AutoTagUiState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto-tag generation failed", e)
                _autoTagState.value = AutoTagUiState.Error(
                    e.localizedMessage ?: "Could not generate suggestions.",
                )
            }
        }
    }

    private fun buildConversationPrompt(latestQuestion: String): String {
        val prior = _messages.value.dropLast(1).takeLast(6)
        if (prior.isEmpty()) return latestQuestion
        return buildString {
            appendLine("Previous conversation:")
            prior.forEach { msg ->
                val role = if (msg.isUser) "User" else "Assistant"
                appendLine("$role: ${msg.text}")
            }
            appendLine()
            append("New question: ")
            append(latestQuestion)
        }
    }

    private suspend fun buildDocumentContent(
        file: VaultFileEntity,
        physicalFile: File,
        prompt: String,
    ): Content = withContext(Dispatchers.IO) {
        val metaHeader = buildString {
            appendLine("File name: ${file.displayName}")
            appendLine("File type: ${file.fileCategory.label} (${file.mimeType})")
            if (file.pageCount > 0) appendLine("Pages: ${file.pageCount}")
            if (file.notes.isNotBlank()) appendLine("Existing user notes: ${file.notes}")
        }

        when {
            file.fileCategory == FileCategory.PDF && physicalFile.exists() -> {
                if (physicalFile.length() in 1..MAX_INLINE_PDF_BYTES) {
                    val bytes = physicalFile.readBytes()
                    content {
                        text(metaHeader)
                        inlineData(bytes, "application/pdf")
                        text(prompt)
                    }
                } else {
                    val renderedPages = renderSamplePdfPages(physicalFile, maxPages = 3)
                    content {
                        text("$metaHeader\n(Large PDF: showing first ${renderedPages.size} rendered pages.)")
                        renderedPages.forEach { bmp -> image(bmp) }
                        text(prompt)
                    }
                }
            }
            file.fileCategory == FileCategory.IMAGE && physicalFile.exists() -> {
                val bitmap = decodeScaledBitmap(physicalFile, maxDimension = 1400)
                content {
                    text(metaHeader)
                    if (bitmap != null) {
                        image(bitmap)
                    } else {
                        text("(Image pixels could not be decoded; answer from metadata only.)")
                    }
                    text(prompt)
                }
            }
            isTextPreviewable(file.extension, file.mimeType) && physicalFile.exists() -> {
                val rawText = physicalFile.readText(Charsets.UTF_8)
                val trimmedText = if (rawText.length > MAX_TEXT_CHARS) {
                    rawText.take(MAX_TEXT_CHARS) + "\n\n[Truncated for length]"
                } else {
                    rawText
                }
                content {
                    text("$metaHeader\nDocument text:\n$trimmedText\n\nTask:\n$prompt")
                }
            }
            else -> {
                content {
                    text(
                        "$metaHeader\n(This binary file format cannot be sent inline; " +
                            "respond helpfully based on metadata and suggest next steps.)\n\n$prompt",
                    )
                }
            }
        }
    }

    private fun decodeScaledBitmap(file: File, maxDimension: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val largest = maxOf(bounds.outWidth, bounds.outHeight)
            if (largest <= 0) return null
            var sample = 1
            while (largest / sample > maxDimension) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun renderSamplePdfPages(file: File, maxPages: Int): List<Bitmap> {
        val result = mutableListOf<Bitmap>()
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = minOf(renderer.pageCount, maxPages)
                    for (idx in 0 until count) {
                        renderer.openPage(idx).use { page ->
                            val targetWidth = 1024
                            val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                            val targetHeight = (page.height * scale).toInt().coerceIn(400, 1600)
                            val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(AndroidColor.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            result.add(bmp)
                        }
                    }
                }
            }
        }
        return result
    }
}
