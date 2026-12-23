package com.dloren.mispantallas.data

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Comprueba cuándo se escribe la copia automática, y que se note si no está quedando guardada. */
class AutoBackupTest {

    private val hour = 60 * 60 * 1000L
    private val start = 1_800_000_000_000L

    /** El archivo donde se guarda la copia, que puede fallar de distintas maneras. */
    private class FakeFile(var text: String? = "") {
        var failsToWrite = false
        var forgetsWhatIsWritten = false
        var reads = 0
        var writes = 0

        fun read(): String? = text.also { reads++ }
        fun write(content: String) {
            writes++
            if (failsToWrite) throw IOException("sin lugar")
            if (!forgetsWhatIsWritten) text = content
        }
    }

    private fun BackupProgress.save(
        file: FakeFile,
        content: String,
        at: Long,
        checkNow: Boolean = false
    ): BackupProgress = update(
        content = content,
        now = at,
        checkNow = checkNow,
        read = file::read,
        isFromOtherPhone = { it.startsWith("otro") },
        write = file::write
    )

    // --- Cuándo se escribe ---

    @Test
    fun `se guarda si hubo cambios y si no, no`() {
        val file = FakeFile()
        val first = BackupProgress().save(file, "una", at = start)
        assertEquals("una" to 1, file.text to file.writes)
        assertEquals(start, first.savedMillis)
        assertFalse(first.isFailing)

        assertEquals(first, first.save(file, "una", at = start + hour))
        assertEquals(1, file.writes)

        val second = first.save(file, "dos", at = start + 2 * hour)
        assertEquals("dos" to 2, file.text to file.writes)
        assertEquals(start + 2 * hour, second.savedMillis)
        assertEquals("sin dudas no se lee el archivo cada vez", 1, file.reads)
    }

    @Test
    fun `una vez al dia se mira que siga ahi`() {
        val file = FakeFile()
        val saved = BackupProgress().save(file, "una", at = start)
        // La revisión diaria no cae siempre a la misma hora: a las 23 también toca.
        val checked = saved.save(file, "una", at = start + 23 * hour)

        assertEquals(2, file.reads)
        assertEquals("está igual: no se vuelve a escribir", 1, file.writes)
        assertEquals(start + 23 * hour, checked.checkedMillis)
        assertEquals("la fecha es la de la última copia", start, checked.savedMillis)
        // Lo mismo si se pide en el momento, o si al teléfono le corrieron la fecha para atrás.
        checked.save(file, "una", at = start + 24 * hour, checkNow = true)
        checked.save(file, "una", at = start - 500 * hour)
        assertEquals(4 to 1, file.reads to file.writes)
    }

    @Test
    fun `la primera se revisa a la proxima, aunque no haya cambios`() {
        val file = FakeFile("una")
        val first = BackupProgress().written("una", now = start)
        assertEquals("una" to 0, file.text to file.writes)

        assertFalse(first.save(file, "una", at = start + 60_000).isFailing)
        assertEquals(1 to 0, file.reads to file.writes)
        // Si el lugar dijo que la guardó y no la guardó.
        val empty = FakeFile("")
        assertTrue(first.save(empty, "una", at = start + 60_000).isFailing)
        assertEquals("una", empty.text)
    }

    @Test
    fun `si se borro o se daño, se vuelve a guardar`() {
        listOf(null, "", "{\"version\": 2, \"acc").forEach { damaged ->
            val file = FakeFile()
            val saved = BackupProgress().save(file, "una", at = start)
            file.text = damaged

            val again = saved.save(file, "una", at = start + 25 * hour)
            assertEquals("una", file.text)
            assertTrue("queda en duda hasta verla en el archivo", again.isFailing)
            assertFalse(again.save(file, "una", at = start + 25 * hour).isFailing)
        }
    }

    // --- Cuando no se puede ---

    @Test
    fun `si falla se reintenta, y a las horas se avisa`() {
        val file = FakeFile()
        val saved = BackupProgress().save(file, "una", at = start)
        file.failsToWrite = true

        val failed = saved.save(file, "dos", at = start + hour)
        assertEquals(start + hour, failed.failingSinceMillis)
        assertEquals("la última buena", start, failed.savedMillis)
        assertFalse(failed.needsAttention(start + 2 * hour))

        val stillFailing = failed.save(file, "dos", at = start + 14 * hour)
        assertEquals("cuenta desde la primera", start + hour, stillFailing.failingSinceMillis)
        assertTrue(stillFailing.needsAttention(start + 14 * hour))

        file.failsToWrite = false
        val written = stillFailing.save(file, "dos", at = start + 15 * hour)
        assertEquals("dos", file.text)
        assertFalse(written.save(file, "dos", at = start + 15 * hour).isFailing)
    }

    @Test
    fun `si el lugar dice que guardo pero no guarda, se nota`() {
        val file = FakeFile().apply { forgetsWhatIsWritten = true }
        var progress = BackupProgress().save(file, "una", at = start)
        assertFalse("al principio no hay cómo saberlo", progress.isFailing)

        progress = progress.save(file, "dos", at = start + 25 * hour)
        progress = progress.save(file, "dos", at = start + 25 * hour)
        assertTrue(progress.isFailing)
        progress = progress.save(file, "tres", at = start + 38 * hour)
        assertTrue(progress.needsAttention(start + 38 * hour))
    }

    @Test
    fun `la copia de otro telefono no se pisa`() {
        val file = FakeFile()
        val saved = BackupProgress().save(file, "una", at = start)
        file.text = "otro"

        // Ni con cambios para guardar ni sin ellos: el que quedó en un cajón también revisa a diario.
        listOf("una", "dos").forEach { content ->
            val blocked = saved.save(file, content, at = start + 25 * hour)
            assertEquals("otro" to 1, file.text to file.writes)
            assertTrue(blocked.isFailing && blocked.isFileTaken)
            assertTrue(blocked.save(file, "tres", at = start + 40 * hour).needsAttention(start + 40 * hour))
            assertEquals("otro", file.text)
        }
    }

    @Test
    fun `si el archivo vuelve a estar libre, sigue sola`() {
        val file = FakeFile()
        val saved = BackupProgress().save(file, "una", at = start)
        file.text = "otro"
        val blocked = saved.save(file, "dos", at = start + 25 * hour)
        file.text = null

        val written = blocked.save(file, "dos", at = start + 26 * hour)
        assertEquals("dos", file.text)
        assertFalse("ya no es por la otra copia", written.isFileTaken)
        assertEquals(BackupProgress().written("dos", start + 26 * hour).copy(checkedMillis = start + 27 * hour), written.save(file, "dos", at = start + 27 * hour))
    }

    @Test
    fun `una mas vieja de este mismo telefono si se reemplaza`() {
        val file = FakeFile()
        val saved = BackupProgress().save(file, "una", at = start).save(file, "dos", at = start + hour)
        file.text = "una"

        saved.save(file, "dos", at = start + 25 * hour)
        assertEquals("dos", file.text)
    }

    // --- Dónde está ---

    @Test
    fun `se sabe si esta en el telefono o en google drive`() {
        fun at(uri: String) = AutoBackupState(uri = uri)

        assertTrue(at("content://com.android.externalstorage.documents/document/primary%3ADownload%2Fa.json").isOnThisPhone)
        assertTrue(at("content://com.android.providers.downloads.documents/document/12").isOnThisPhone)
        val drive = at("content://com.google.android.apps.docs.storage/document/acc%3D1%3Bdoc%3Dencoded%3Dabc")
        assertEquals(true to false, drive.isInGoogleDrive to drive.isOnThisPhone)
        assertFalse(AutoBackupState().isOn)
        assertFalse(AutoBackupState().isOnThisPhone)
    }
}
