package com.dloren.mispantallas.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.autoBackupDataStore by preferencesDataStore(name = "auto_backup_prefs")

/** Dónde se guarda la copia automática y cómo va, para seguir igual al volver a abrir la app. */
class AutoBackupPreferences(private val context: Context) {

    private object Keys {
        val URI = stringPreferencesKey("uri")
        val FILE_NAME = stringPreferencesKey("file_name")
        val ID = stringPreferencesKey("id")
        val SAVED_HASH = stringPreferencesKey("saved_hash")
        val SAVED_AT = longPreferencesKey("saved_at")
        val CHECKED_AT = longPreferencesKey("checked_at")
        val FAILING_SINCE = longPreferencesKey("failing_since")
        val IS_FILE_TAKEN = booleanPreferencesKey("is_file_taken")
    }

    val state: Flow<AutoBackupState> = context.autoBackupDataStore.data.map {
        AutoBackupState(
            uri = it[Keys.URI],
            fileName = it[Keys.FILE_NAME] ?: "",
            id = it[Keys.ID] ?: "",
            progress = BackupProgress(
                savedHash = it[Keys.SAVED_HASH] ?: "",
                savedMillis = it[Keys.SAVED_AT] ?: 0L,
                checkedMillis = it[Keys.CHECKED_AT] ?: 0L,
                failingSinceMillis = it[Keys.FAILING_SINCE] ?: 0L,
                isFileTaken = it[Keys.IS_FILE_TAKEN] ?: false
            )
        )
    }

    suspend fun read(): AutoBackupState = state.first()

    suspend fun save(state: AutoBackupState) {
        context.autoBackupDataStore.edit {
            it.clear()
            val uri = state.uri ?: return@edit
            it[Keys.URI] = uri
            it[Keys.FILE_NAME] = state.fileName
            it[Keys.ID] = state.id
            it.put(state.progress)
        }
    }

    /** Anota cómo va la copia [id], salvo que mientras tanto se haya desactivado o cambiado de lugar. */
    suspend fun saveProgress(id: String, progress: BackupProgress) {
        context.autoBackupDataStore.edit {
            if (it[Keys.ID] == id) it.put(progress)
        }
    }

    private fun MutablePreferences.put(progress: BackupProgress) {
        this[Keys.SAVED_HASH] = progress.savedHash
        this[Keys.SAVED_AT] = progress.savedMillis
        this[Keys.CHECKED_AT] = progress.checkedMillis
        this[Keys.FAILING_SINCE] = progress.failingSinceMillis
        this[Keys.IS_FILE_TAKEN] = progress.isFileTaken
    }
}
