package com.dloren.mispantallas.data

import com.dloren.mispantallas.util.DateUtils
import com.dloren.mispantallas.util.DateUtils.toStartOfDayMillis
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Comprueba cómo quedan las fechas y el precio al renovarle la pantalla a un cliente. */
class RentalRenewalTest {

    private fun day(text: String): Long = LocalDate.parse(text).toStartOfDayMillis()
    private fun Account.start() = DateUtils.toLocalDate(startDateMillis).toString()
    private fun Account.end() = DateUtils.toLocalDate(endDateMillis).toString()

    /** Vence el 31 de enero de 2027. */
    private val rental = Account(
        id = 1, platform = "Netflix", clientName = "Marisol", startDateMillis = day("2027-01-01"), durationDays = 30, price = 15000.0
    )

    @Test
    fun `si no vencio, los dias se suman a los que le quedan`() {
        listOf("2027-01-10", "2027-01-30", "2027-01-31").map { day(it) }.forEach { today ->
            val renewed = rental.renewed(days = 30, startMillis = rental.renewalStartMillis(now = today))

            assertEquals("2027-01-31" to "2027-03-02", renewed.start() to renewed.end())
            assertEquals(rental.remainingDays(today) + 30, renewed.remainingDays(today))
        }
    }

    @Test
    fun `si ya vencio, se cuenta desde hoy o desde que vencio`() {
        val today = day("2027-02-05")

        val fromToday = rental.renewed(days = 30, startMillis = rental.renewalStartMillis(now = today))
        val fromExpiry = rental.renewed(days = 30, startMillis = rental.renewalStartMillis(fromExpiry = true, now = today))

        assertEquals("2027-02-05" to "2027-03-07", fromToday.start() to fromToday.end())
        assertEquals("2027-01-31" to "2027-03-02", fromExpiry.start() to fromExpiry.end())
    }

    @Test
    fun `la hora a la que se renueva no cambia el dia`() {
        val night = day("2027-02-05") + (23 * 60 + 59) * 60_000L

        assertEquals(day("2027-02-05"), rental.renewalStartMillis(now = night))
    }

    @Test
    fun `renovar al cliente no mueve los dias del proveedor`() {
        // Una sigue la fecha del alquiler y la otra tiene la suya.
        val carrier = rental.copy(renewEveryDays = 30)
        val ownDate = carrier.copy(providerStartMillis = day("2027-01-15"))
        val today = day("2027-01-30")

        listOf(carrier, ownDate).forEach { account ->
            val renewed = account.renewed(days = 30, startMillis = account.renewalStartMillis(now = today))
            assertEquals(account.providerRemainingDays(today), renewed.providerRemainingDays(today))
        }
        assertEquals(0L, rental.renewed(30, rental.renewalStartMillis(now = today)).providerStartMillis)
    }

    @Test
    fun `solo cambian las fechas, los dias y el precio`() {
        val renewed = rental.renewed(days = 60, startMillis = day("2027-01-31"), price = 25000.0)

        assertEquals(rental.copy(startDateMillis = day("2027-01-31"), durationDays = 60, price = 25000.0), renewed)
    }

    @Test
    fun `el precio va con los dias`() {
        assertEquals(15000.0, rental.priceFor(30), 0.0)
        assertEquals(30000.0, rental.priceFor(60), 0.0)
        assertEquals(7500.0, rental.priceFor(15), 0.0)
        assertEquals(1.17, rental.copy(price = 3.5).priceFor(10), 0.0)
        assertEquals(0.0, rental.copy(price = 0.0).priceFor(60), 0.0)
        assertEquals(15000.0, rental.copy(durationDays = 0).priceFor(30), 0.0)
        assertEquals(0.0, rental.priceFor(0), 0.0)
    }
}
