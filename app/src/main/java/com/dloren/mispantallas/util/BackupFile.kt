package com.dloren.mispantallas.util

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException

/** Lee y escribe el archivo de respaldo que eligió el usuario, en el teléfono o en internet. */
object BackupFile {

    /**
     * Las formas de abrirlo para escribir, de la más segura a la menos. La "t" lo vacía antes: sin
     * ella, desde Android 10 puede quedar al final un pedazo de lo anterior. No todos los lugares
     * aceptan las tres: de Google Drive hay reportes de que rechaza "wt" y de que con "w" reemplaza
     * el archivo entero.
     */
    private val WRITE_MODES = listOf("wt", "rwt", "w")

    /** Lo que tiene el archivo; null si no se puede leer. */
    fun read(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
    }.getOrNull()

    /** Reemplaza todo lo que tenía el archivo. Falla con una excepción si no se puede. */
    fun write(resolver: ContentResolver, uri: Uri, text: String) {
        val stream = WRITE_MODES.firstNotNullOfOrNull { mode ->
            runCatching { resolver.openOutputStream(uri, mode) }.getOrNull()
        } ?: throw IOException("No se pudo abrir $uri")
        stream.use { it.write(text.toByteArray()) }
    }
}
