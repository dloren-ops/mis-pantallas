package com.dloren.mispantallas.data

import java.security.MessageDigest

/** Cada cuánto se mira si la copia sigue en el archivo: menos de un día, para que toque a diario. */
private const val CHECK_EVERY_MILLIS = 20 * 60 * 60 * 1000L

/** Cuánto tiene que llevar fallando para avisar: antes puede ser algo pasajero, como no tener internet. */
private const val WARN_AFTER_MILLIS = 12 * 60 * 60 * 1000L

/** Los lugares de Android que guardan en el mismo teléfono: descargas, documentos, fotos. */
private val ON_PHONE_PLACES = setOf(
    "com.android.externalstorage.documents",
    "com.android.providers.downloads.documents",
    "com.android.providers.media.documents"
)
private const val GOOGLE_DRIVE = "com.google.android.apps.docs"

/**
 * La copia automática: en qué archivo se guarda y cómo va. Sin [uri] está apagada. El [id] cambia
 * cada vez que se activa y va también en el archivo, para saber si lo que hay ahí es de este teléfono.
 */
data class AutoBackupState(
    val uri: String? = null,
    val fileName: String = "",
    val id: String = "",
    val progress: BackupProgress = BackupProgress()
) {
    val isOn: Boolean get() = uri != null

    /** Si se pierde el teléfono, la copia se pierde con él. */
    val isOnThisPhone: Boolean get() = place in ON_PHONE_PLACES
    val isInGoogleDrive: Boolean get() = place.startsWith(GOOGLE_DRIVE)

    private val place: String get() = uri.orEmpty().removePrefix("content://").substringBefore('/')
}

/**
 * Lo que se recuerda de una copia a la siguiente. [savedHash] identifica lo último que se escribió y
 * [failingSinceMillis] es desde cuándo no se logra guardar; 0 si va bien. Con [isFileTaken] es
 * porque en el archivo hay otra copia, que no es la de este teléfono.
 */
data class BackupProgress(
    val savedHash: String = "",
    val savedMillis: Long = 0L,
    val checkedMillis: Long = 0L,
    val failingSinceMillis: Long = 0L,
    val isFileTaken: Boolean = false
) {
    val isFailing: Boolean get() = failingSinceMillis != 0L

    /** Si lleva fallando tanto que hay que avisar. */
    fun needsAttention(now: Long = System.currentTimeMillis()): Boolean =
        isFailing && now - failingSinceMillis >= WARN_AFTER_MILLIS

    /** Se escribió [content]. Si de verdad quedó guardado se sabe al mirar el archivo. */
    internal fun written(content: String, now: Long = System.currentTimeMillis()): BackupProgress =
        copy(savedHash = content.sha256(), savedMillis = now, isFileTaken = false)

    internal fun failing(now: Long): BackupProgress =
        if (isFailing) this else copy(failingSinceMillis = now)
}

/**
 * Deja [content] en el archivo de la copia, si hace falta, y devuelve cómo quedó todo. [read] dice
 * qué hay en el archivo (null si no se puede leer) y [write] lo reemplaza o falla con una excepción.
 *
 * Que [write] no falle no alcanza: un lugar de internet puede recibir la copia y no guardarla. Por
 * eso una vez al día, siempre que venga fallando o si se pide con [checkNow], se mira qué hay en el
 * archivo. Si es de otro teléfono ([isFromOtherPhone]) no se toca: al cambiar de teléfono, el viejo
 * seguiría poniendo sus datos encima de los del nuevo.
 */
internal fun BackupProgress.update(
    content: String,
    now: Long = System.currentTimeMillis(),
    checkNow: Boolean = false,
    read: () -> String?,
    isFromOtherPhone: (String) -> Boolean,
    write: (String) -> Unit
): BackupProgress {
    val hash = content.sha256()
    val check = checkNow || isFailing || now - checkedMillis !in 0 until CHECK_EVERY_MILLIS
    if (hash == savedHash && !check) return this

    var wasLost = false
    if (check) {
        val current = read()
        val currentHash = current?.sha256()
        if (currentHash == hash) {
            return BackupProgress(
                savedHash = hash,
                savedMillis = if (hash == savedHash) savedMillis else now,
                checkedMillis = now
            )
        }
        if (current != null && isFromOtherPhone(current)) return failing(now).copy(isFileTaken = true)
        wasLost = savedHash.isNotEmpty() && currentHash != savedHash
    }
    if (runCatching { write(content) }.isFailure) return failing(now)
    val written = written(content, now).copy(checkedMillis = if (check) now else checkedMillis)
    // Si la anterior no quedó, de esta tampoco hay seguridad hasta verla en el archivo.
    return if (wasLost) written.failing(now) else written
}

private fun String.sha256(): String =
    MessageDigest.getInstance("SHA-256").digest(toByteArray()).joinToString("") { "%02x".format(it) }
