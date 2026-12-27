package com.jchuang1977.numbertrail.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jchuang1977.numbertrail.domain.model.AppSettings
import com.jchuang1977.numbertrail.domain.model.SavedGameSnapshot
import com.jchuang1977.numbertrail.domain.model.UserProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "number_trail_prefs")

class AppPreferencesStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        allowStructuredMapKeys = true
    }

    private object Keys {
        val USER_PROGRESS = stringPreferencesKey("user_progress_json")
        val APP_SETTINGS = stringPreferencesKey("app_settings_json")
        val SAVED_SNAPSHOT = stringPreferencesKey("saved_snapshot_json")
    }

    val progressFlow: Flow<UserProgress> = context.dataStore.data
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e
        }
        .map { prefs ->
            val raw = prefs[Keys.USER_PROGRESS]
            if (raw.isNullOrBlank()) UserProgress()
            else runCatching { json.decodeFromString<UserProgress>(raw) }.getOrDefault(UserProgress())
        }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data
        .catch { e ->
            if (e is CancellationException) throw e
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e
        }
        .map { prefs ->
            val raw = prefs[Keys.APP_SETTINGS]
            if (raw.isNullOrBlank()) AppSettings()
            else runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
        }

    suspend fun updateProgress(transform: (UserProgress) -> UserProgress): UserProgress {
        var result = UserProgress()
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.USER_PROGRESS]?.let {
                runCatching { json.decodeFromString<UserProgress>(it) }.getOrNull()
            } ?: UserProgress()
            result = transform(current)
            prefs[Keys.USER_PROGRESS] = json.encodeToString(UserProgress.serializer(), result)
        }
        return result
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.APP_SETTINGS]?.let {
                runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull()
            } ?: AppSettings()
            val updated = transform(current)
            prefs[Keys.APP_SETTINGS] = json.encodeToString(AppSettings.serializer(), updated)
        }
    }

    suspend fun saveGameSnapshot(snapshot: SavedGameSnapshot?) {
        context.dataStore.edit { prefs ->
            if (snapshot == null) {
                prefs.remove(Keys.SAVED_SNAPSHOT)
            } else {
                prefs[Keys.SAVED_SNAPSHOT] = json.encodeToString(SavedGameSnapshot.serializer(), snapshot)
            }
        }
    }

    suspend fun loadGameSnapshot(modeKey: String): SavedGameSnapshot? {
        val raw = context.dataStore.data.first()[Keys.SAVED_SNAPSHOT] ?: return null
        val snapshot = runCatching { json.decodeFromString<SavedGameSnapshot>(raw) }.getOrNull()
        return snapshot?.takeIf { it.modeKey == modeKey }
    }

    suspend fun resetAllProgress() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.USER_PROGRESS)
            prefs.remove(Keys.SAVED_SNAPSHOT)
        }
    }
}
