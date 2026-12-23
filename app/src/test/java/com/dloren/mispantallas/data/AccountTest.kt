package com.dloren.mispantallas.data

import com.dloren.mispantallas.util.DateUtils
import com.dloren.mispantallas.util.DateUtils.toStartOfDayMillis
import org.junit.Assert.assertEquals
import org.junit.Test

/** Comprueba el orden de la pestaña Nuevas: las cuentas recién creadas arriba. */
class AccountTest {

    private fun profiles(
        email: String,
        ids: LongRange,
        startedDaysAgo: Long = 0,
        platform: String = "Netflix"
    ): List<Account> = ids.map {
        Account(
            id = it,
            email = email,
            platform = platform,
            startDateMillis = DateUtils.today().minusDays(startedDaysAgo).toStartOfDayMillis()
        )
    }

    private fun List<Account>.newestFirstIds(): List<Long> = newestFirst().map { it.id }

    @Test
    fun `las recien creadas van primero con sus perfiles en orden`() {
        val old = profiles("vieja@correo.com", 1L..2L, startedDaysAgo = 25)
        val middle = profiles("media@correo.com", 3L..5L, startedDaysAgo = 9)
        val new = profiles("nueva@correo.com", 6L..8L, startedDaysAgo = 1)

        assertEquals(listOf(6L, 7L, 8L, 3L, 4L, 5L, 1L, 2L), (old + middle + new).newestFirstIds())
    }

    @Test
    fun `cuenta cuando se crearon y no los dias que les quedan`() {
        val old = profiles("vieja@correo.com", 1L..1L, startedDaysAgo = 1).map { it.copy(durationDays = 90) }
        val new = profiles("nueva@correo.com", 2L..2L, startedDaysAgo = 9).map { it.copy(durationDays = 15) }

        assertEquals(listOf(2L, 1L), (old + new).newestFirstIds())
    }

    @Test
    fun `si a una cuenta vieja se le crean mas perfiles suben solo los nuevos`() {
        val old = profiles("vieja@correo.com", 1L..2L)
        val other = profiles("otra@correo.com", 3L..3L)
        val more = profiles(" Vieja@correo.com", 4L..5L)

        assertEquals(listOf(4L, 5L, 3L, 1L, 2L), (old + other + more).newestFirstIds())
    }

    @Test
    fun `el mismo correo en otra plataforma es otra cuenta y sin correo va cada una por su lado`() {
        val netflix = profiles("mismo@correo.com", 1L..2L)
        val spotify = profiles("mismo@correo.com", 3L..3L, platform = "Spotify")
        val noEmail = profiles("", 4L..5L)

        assertEquals(listOf(5L, 4L, 3L, 1L, 2L), (netflix + spotify + noEmail).newestFirstIds())
    }
}
