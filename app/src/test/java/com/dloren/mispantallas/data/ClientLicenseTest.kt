package com.dloren.mispantallas.data

import com.dloren.mispantallas.util.DateUtils
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Comprueba cuánto queda una licencia al sumarle tiempo y cuándo se le avisa al revendedor. */
class ClientLicenseTest {

    /** Hoy más [days] días, a las [hour] en punto. */
    private fun at(days: Long, hour: Int): Long =
        DateUtils.today().plusDays(days).atTime(LocalTime.of(hour, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val now = at(0, hour = 10)

    // --- Sumar tiempo desde el panel ---

    @Test
    fun `los meses se suman al vencimiento si sigue activa`() {
        val active = ClientLicense(expiresAtMillis = at(5, hour = 18))

        assertEquals(active.expiresAtMillis + TimeUnit.DAYS.toMillis(30), active.expiryAfter(months = 1, now = now))
        assertEquals(active.expiresAtMillis + TimeUnit.DAYS.toMillis(360), active.expiryAfter(months = 12, now = now))
    }

    @Test
    fun `cuentan desde ahora si ya vencio o nunca se activo`() {
        listOf(0L, at(-40, hour = 18), at(0, hour = 9)).forEach { expiresAt ->
            assertEquals(now + TimeUnit.DAYS.toMillis(30), ClientLicense(expiresAtMillis = expiresAt).expiryAfter(months = 1, now = now))
        }
    }

    // --- Cuándo avisar ---

    @Test
    fun `los dias que faltan no dependen de la hora`() {
        assertEquals(0L, licenseDaysLeft(at(0, hour = 23), now))
        assertEquals(1L, licenseDaysLeft(at(1, hour = 1), now = at(0, hour = 23)))
        assertEquals(1L, licenseDaysLeft(at(1, hour = 23), now = at(0, hour = 1)))
        assertEquals(-1L, licenseDaysLeft(at(-1, hour = 23), now))
    }

    @Test
    fun `se avisa los ultimos cinco dias, hasta que vence`() {
        listOf(at(0, hour = 11), at(1, hour = 0), at(5, hour = 23)).forEach { assertTrue(isLicenseEnding(it, now)) }
        listOf(at(6, hour = 0), at(300, hour = 0), at(0, hour = 9), at(-3, hour = 0), 0L).forEach {
            assertFalse(isLicenseEnding(it, now))
        }
    }

    private fun endingAt(cached: Long, online: ClientLicense?): Long? =
        runBlocking { licenseEndingAt(cached, deviceId = "este", now = now) { online } }

    private fun online(expiresAt: Long, device: String = "este") = ClientLicense(expiresAtMillis = expiresAt, boundDeviceId = device)

    @Test
    fun `si ya la renovaron no se avisa aunque la app no se haya abierto`() {
        val soon = at(3, hour = 18)

        assertEquals(soon, endingAt(cached = soon, online = online(soon)))
        assertEquals(null, endingAt(cached = soon, online = online(at(33, hour = 18))))
    }

    @Test
    fun `sin internet vale la fecha guardada`() {
        assertEquals(at(3, hour = 18), endingAt(cached = at(3, hour = 18), online = null))
        assertEquals(null, endingAt(cached = at(20, hour = 18), online = null))
    }

    @Test
    fun `si cerraron la sesion de este telefono no se avisa`() {
        val soon = at(3, hour = 18)

        listOf("", "otro").forEach { device -> assertEquals(null, endingAt(cached = soon, online = online(soon, device))) }
    }

    @Test
    fun `si falta bastante ni se pregunta`() = runBlocking {
        assertEquals(null, licenseEndingAt(at(20, hour = 18), deviceId = "este", now = now) { error("no hacía falta") })
    }
}
