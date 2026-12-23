package com.dloren.mispantallas.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.dloren.mispantallas.util.AccountBackup
import com.dloren.mispantallas.util.BackupData
import com.dloren.mispantallas.util.BackupFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * La copia que la app guarda sola en un archivo elegido por el usuario, en Google Drive o donde
 * quiera. Android le presta a la app el permiso para ese archivo y nada más.
 */
class AutoBackupRepository(private val context: Context) {

    private val backups by lazy { BackupRepository(AppDatabase.getInstance(context)) }
    private val prefs = AutoBackupPreferences(context)
    private val resolver = context.contentResolver

    val state: Flow<AutoBackupState> = prefs.state

    /**
     * El respaldo que ya hay en el archivo, si trae algo que no está en el teléfono: es la copia de
     * otro teléfono o de antes de reinstalar, y escribirle encima la borraría.
     */
    suspend fun otherDataIn(uri: Uri): BackupData? = withContext(Dispatchers.IO) {
        BackupFile.read(resolver, uri)
            ?.let(AccountBackup::fromJsonOrNull)
            ?.takeIf { !backups.missing(it).isEmpty }
    }

    /** Empieza a guardar en [uri] con una primera copia. Si no se puede, todo sigue como estaba. */
    suspend fun start(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val isStarted = runCatching {
            resolver.takePersistableUriPermission(uri, READ_AND_WRITE)
            val id = UUID.randomUUID().toString()
            val content = content(id)
            if (content != null) BackupFile.write(resolver, uri, content)
            val progress = content?.let { BackupProgress().written(it) } ?: BackupProgress()
            prefs.save(AutoBackupState(uri.toString(), fileName(uri), id, progress))
        }.isSuccess
        keepOnlyPermissionFor(prefs.read().uri)
        isStarted
    }

    /** Guarda la copia si cambió algo desde la última. Con [checkNow] mira también que siga ahí. */
    suspend fun save(checkNow: Boolean = false): BackupProgress = lock.withLock {
        val progress = update(checkNow)
        if (!progress.isFailing) return progress
        // Puede ser algo pasajero: se prueba otra vez enseguida, sin esperar a la próxima.
        delay(RETRY_DELAY_MILLIS)
        return update()
    }

    /** Deja de guardar. El archivo queda donde está, con la última copia. */
    suspend fun stop() {
        prefs.save(AutoBackupState())
        keepOnlyPermissionFor(null)
    }

    private suspend fun update(checkNow: Boolean = false): BackupProgress = withContext(Dispatchers.IO) {
        val state = prefs.read()
        val file = state.uri?.let(Uri::parse) ?: return@withContext state.progress
        val content = content(state.id) ?: return@withContext state.progress
        val progress = state.progress.update(
            content = content,
            checkNow = checkNow,
            read = { BackupFile.read(resolver, file) },
            isFromOtherPhone = { text ->
                AccountBackup.fromJsonOrNull(text)?.let { !it.isEmpty && it.autoBackupId != state.id } ?: false
            },
            write = { BackupFile.write(resolver, file, it) }
        )
        if (progress != state.progress) prefs.saveProgress(state.id, progress)
        progress
    }

    /** null si el teléfono no tiene nada: no hay qué copiar, y borraría lo que haya en el archivo. */
    private suspend fun content(id: String): String? =
        backups.export().takeUnless { it.isEmpty }?.let { AccountBackup.toJson(it.copy(autoBackupId = id)) }

    private fun fileName(uri: Uri): String = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull().orEmpty()

    /** Devuelve los permisos de los archivos que ya no se usan. */
    private fun keepOnlyPermissionFor(uri: String?) {
        resolver.persistedUriPermissions.map { it.uri }.filter { it.toString() != uri }.forEach {
            runCatching { resolver.releasePersistableUriPermission(it, READ_AND_WRITE) }
        }
    }

    private companion object {
        const val READ_AND_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        const val RETRY_DELAY_MILLIS = 2_000L

        /** Uno solo para toda la app: dos copias a la vez se pisarían en el archivo. */
        val lock = Mutex()
    }
}
