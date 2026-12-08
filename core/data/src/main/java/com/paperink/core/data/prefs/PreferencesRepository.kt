package com.paperink.core.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.paperInkStore: DataStore<Preferences> by preferencesDataStore(name = "paper_ink")

data class AppPreferences(
    val themeMode: String = "system",
    val libraryView: String = "grid",
    val librarySort: String = "recent",
    /** The folder the person pointed Elvira at for finding books, and its display name. */
    val bookFolderUri: String? = null,
    val bookFolderName: String? = null,
    /** Profile, typed by him and kept on this phone only. */
    val profileName: String = "",
    val avatarPath: String? = null,
    /** small, default or large; applied to reading type only. */
    val fontScale: String = "default",
    /** en, ar, or system. */
    val language: String = "system",
    /** system, dim or bright: the reading screen's own brightness. */
    val readerBrightness: String = "system",
    /** auto, portrait or landscape: the reading screen's own orientation lock. */
    val readerOrientation: String = "auto",
    /** True once the phone has been looked through on its own, so it is not done again. */
    val phoneScanDone: Boolean = false,
    /**
     * Whether Elvira may ask a public catalogue about a book whose own file left a gap in its
     * author or description. On by default, and the screen says so when it is off.
     */
    val onlineMetadata: Boolean = true,
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val libraryView = stringPreferencesKey("library_view")
        val librarySort = stringPreferencesKey("library_sort")
        val bookFolderUri = stringPreferencesKey("book_folder_uri")
        val bookFolderName = stringPreferencesKey("book_folder_name")
        val profileName = stringPreferencesKey("profile_name")
        val avatarPath = stringPreferencesKey("avatar_path")
        val fontScale = stringPreferencesKey("font_scale")
        val language = stringPreferencesKey("language")
        val readerBrightness = stringPreferencesKey("reader_brightness")
        val readerOrientation = stringPreferencesKey("reader_orientation")
        val phoneScanDone = booleanPreferencesKey("phone_scan_done")
        val onlineMetadata = booleanPreferencesKey("online_metadata")
    }

    val preferences: Flow<AppPreferences> = context.paperInkStore.data.map { prefs ->
        AppPreferences(
            themeMode = prefs[Keys.themeMode] ?: "system",
            libraryView = prefs[Keys.libraryView] ?: "grid",
            librarySort = prefs[Keys.librarySort] ?: "recent",
            bookFolderUri = prefs[Keys.bookFolderUri],
            bookFolderName = prefs[Keys.bookFolderName],
            profileName = prefs[Keys.profileName] ?: "",
            avatarPath = prefs[Keys.avatarPath],
            fontScale = prefs[Keys.fontScale] ?: "default",
            language = prefs[Keys.language] ?: "system",
            readerBrightness = prefs[Keys.readerBrightness] ?: "system",
            readerOrientation = prefs[Keys.readerOrientation] ?: "auto",
            phoneScanDone = prefs[Keys.phoneScanDone] ?: false,
            onlineMetadata = prefs[Keys.onlineMetadata] ?: true,
        )
    }

    suspend fun setReaderBrightness(value: String) {
        context.paperInkStore.edit { it[Keys.readerBrightness] = value }
    }

    suspend fun setReaderOrientation(value: String) {
        context.paperInkStore.edit { it[Keys.readerOrientation] = value }
    }

    suspend fun setThemeMode(value: String) {
        context.paperInkStore.edit { it[Keys.themeMode] = value }
    }

    suspend fun setLibraryView(value: String) {
        context.paperInkStore.edit { it[Keys.libraryView] = value }
    }

    suspend fun setLibrarySort(value: String) {
        context.paperInkStore.edit { it[Keys.librarySort] = value }
    }

    /** Reads the saved folder once, for work that starts without a screen watching it. */
    suspend fun current(): AppPreferences = preferences.first()

    suspend fun setBookFolder(uri: String, name: String) {
        context.paperInkStore.edit {
            it[Keys.bookFolderUri] = uri
            it[Keys.bookFolderName] = name
        }
    }

    suspend fun setProfileName(value: String) {
        context.paperInkStore.edit { it[Keys.profileName] = value }
    }

    suspend fun setAvatarPath(value: String?) {
        context.paperInkStore.edit {
            if (value == null) it.remove(Keys.avatarPath) else it[Keys.avatarPath] = value
        }
    }

    suspend fun setFontScale(value: String) {
        context.paperInkStore.edit { it[Keys.fontScale] = value }
    }

    suspend fun setOnlineMetadata(value: Boolean) {
        context.paperInkStore.edit { it[Keys.onlineMetadata] = value }
    }

    suspend fun setPhoneScanDone(value: Boolean) {
        context.paperInkStore.edit { it[Keys.phoneScanDone] = value }
    }

    suspend fun setLanguage(value: String) {
        context.paperInkStore.edit { it[Keys.language] = value }
    }

    suspend fun clearBookFolder() {
        context.paperInkStore.edit {
            it.remove(Keys.bookFolderUri)
            it.remove(Keys.bookFolderName)
        }
    }
}
