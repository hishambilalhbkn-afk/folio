package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.SortOption
import com.example.data.ThemeMode
import com.example.data.ViewMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.folioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "folio_preferences",
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val viewMode: ViewMode = ViewMode.GRID,
    val sortOption: SortOption = SortOption.NEWEST,
)

class UserPreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.folioDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SORT_OPTION = stringPreferencesKey("sort_option")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            viewMode = prefs[Keys.VIEW_MODE]
                ?.let { runCatching { ViewMode.valueOf(it) }.getOrNull() }
                ?: ViewMode.GRID,
            sortOption = prefs[Keys.SORT_OPTION]
                ?.let { runCatching { SortOption.valueOf(it) }.getOrNull() }
                ?: SortOption.NEWEST,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setViewMode(mode: ViewMode) {
        dataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setSortOption(option: SortOption) {
        dataStore.edit { it[Keys.SORT_OPTION] = option.name }
    }
}
