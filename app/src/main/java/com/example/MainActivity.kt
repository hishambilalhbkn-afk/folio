package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.ui.FolioApp
import com.example.ui.VaultViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.theme.FolioTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private val incomingUrisState = mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            val scope = rememberCoroutineScope()
            val credentialManager = remember { CredentialManager.create(this) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            val user = currentUser
            if (user == null) {
                FolioTheme {
                    AuthScreen(
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                    )
                }
            } else {
                val uid = user.uid
                key(uid) {
                    val vm: VaultViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                VaultViewModel(application = application, userId = uid)
                            }
                        },
                    )
                    FolioApp(
                        viewModel = vm,
                        userName = user.displayName ?: user.email?.substringBefore('@') ?: "Folio User",
                        userEmail = user.email,
                        onSignOut = {
                            signOutUser(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = { currentUser = null },
                            )
                        },
                        incomingUris = incomingUrisState.value,
                        onConsumeIncomingUris = { incomingUrisState.value = emptyList() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val extracted = when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = getParcelableStreamUri(intent)
                if (uri != null) listOf(uri) else emptyList()
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                getParcelableStreamUriList(intent)
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri != null) listOf(uri) else emptyList()
            }
            else -> emptyList()
        }
        if (extracted.isNotEmpty()) {
            incomingUrisState.value = extracted
            intent.action = Intent.ACTION_MAIN
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableStreamUri(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

    @Suppress("DEPRECATION")
    private fun getParcelableStreamUriList(intent: Intent): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
        }
}
