package com.dloren.mispantallas.data

import com.dloren.mispantallas.util.DateUtils
import com.dloren.mispantallas.util.DateUtils.toStartOfDayMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Comprueba que en Renovaciones cada cuenta aparezca una sola vez, y que no se pierda de ahí. */
class ProviderRenewalTest {

    private val today = DateUtils.nowStartOfDayMillis()

    private fun daysFromToday(days: Long): Long =
        DateUtils.toLocalDate(today).plusDays(days).toStartOfDayMillis()

    private fun profiles(
        count: Int,
        email: String = "cuenta@correo.com",
        platform: String = "Netflix",
        firstId: Long = 1L
    ): List<Account> = (0 until count).map {
        Account(
            id = firstId + it,
            platform = platform,
            email = email,
            password = "clave",
            profileName = "Perfil ${it + 1}",
            startDateMillis = today
        )
    }

    /** Cinco perfiles creados juntos con renovación cada 30 días desde hoy. */
    private val created = profiles(5).withProviderRenewal(renewEveryDays = 30, startMillis = today)

    private fun Account.renewedOn(startMillis: Long, everyDays: Int = 30) =
        copy(renewEveryDays = everyDays, providerStartMillis = startMillis)

    // --- Crear perfiles ---

    @Test
    fun `cinco perfiles nuevos aparecen una sola vez en renovaciones`() {
        val renewal = created.providerRenewals().single()

        assertEquals(30L, renewal.carrier.providerRemainingDays(now = today))
        assertTrue(renewal.rented.isEmpty())
    }

    @Test
    fun `sin dias de proveedor los perfiles quedan como siempre`() {
        assertEquals(profiles(5), profiles(5).withProviderRenewal(renewEveryDays = 0, startMillis = today))
        assertTrue(profiles(5).providerRenewals().isEmpty())
    }

    @Test
    fun `asignar el perfil a un cliente dias despues no corre la fecha del proveedor`() {
        val sold = created.first().copy(clientPhone = "573001234567", startDateMillis = daysFromToday(10))

        assertEquals(20L, sold.providerRemainingDays(now = daysFromToday(10)))
        assertEquals(30L, sold.remainingDays(now = daysFromToday(10)))
    }

    @Test
    fun `alquilar un perfil sin fecha del proveedor no le reinicia los dias`() {
        val profile = created[1].copy(renewEveryDays = 30, providerStartMillis = 0L, startDateMillis = daysFromToday(-20))

        val sold = profile.rentedTo(Client("Ana", "573001234567"), startMillis = today)

        assertEquals(10L, profile.providerRemainingDays(now = today))
        assertEquals(10L, sold.providerRemainingDays(now = today))
        assertEquals(Client("Ana", "573001234567") to 30L, sold.client to sold.remainingDays(now = today))
    }

    @Test
    fun `alquilar un perfil con fecha del proveedor o sin renovacion no se la cambia`() {
        val carrier = created[0].copy(startDateMillis = daysFromToday(-20)).renewedOn(daysFromToday(-5))
        val other = created[1].copy(startDateMillis = daysFromToday(-20))

        assertEquals(daysFromToday(-5), carrier.rentedTo(Client("Ana"), startMillis = today).providerStartMillis)
        assertEquals(0L, other.rentedTo(Client("Ana"), startMillis = today).providerStartMillis)
    }

    // --- Días que le faltan a cada cliente ---

    @Test
    fun `cada cliente cuenta desde el dia en que se le alquilo`() {
        val profiles = created.take(4)
        val account = listOf(
            profiles[0].copy(clientName = "Ana", startDateMillis = today),
            profiles[1].copy(clientName = "Luis", startDateMillis = daysFromToday(2)),
            profiles[2].copy(clientName = "Sara", startDateMillis = daysFromToday(2), durationDays = 15),
            profiles[3]
        )
        val now = daysFromToday(14)
        val renewal = account.providerRenewals().single()

        assertEquals(listOf(16L, 18L, 3L), renewal.rented.map { it.remainingDays(now) })
        assertEquals(16L, renewal.carrier.providerRemainingDays(now))
        assertEquals(1, renewal.dueSoonClients(now))
        assertEquals(0, renewal.expiredClients(now))
    }

    @Test
    fun `avisa cuantos clientes estan vencidos y cuantos por vencer`() {
        val account = listOf(-5L, 0L, 1L, 2L, 3L, 4L, 30L).mapIndexed { index, daysLeft ->
            created.first().copy(
                id = index + 1L,
                clientName = "cliente $index",
                startDateMillis = daysFromToday(daysLeft - 30)
            )
        }
        val renewal = account.providerRenewals().single()

        assertEquals(2, renewal.expiredClients(today))
        assertEquals(3, renewal.dueSoonClients(today))
    }

    @Test
    fun `quien tiene toda la cuenta es un solo cliente en el aviso`() {
        val renewal = created.take(4)
            .map { it.copy(clientName = "Ana", startDateMillis = daysFromToday(-28)) }
            .providerRenewals()
            .single()

        assertEquals(4, renewal.rented.size)
        assertEquals(1, renewal.dueSoonClients(today))
    }

    // --- Lista de Renovaciones ---

    @Test
    fun `la cuenta muestra los clientes de todos sus perfiles`() {
        val accounts = created.map { account ->
            when (account.id) {
                2L -> account.copy(clientPhone = "573001234567")
                4L -> account.copy(clientPhone = "@Marisol116")
                5L -> account.copy(clientPhone = "573001234567")
                else -> account
            }
        }

        val rented = accounts.reversed().providerRenewals().single().rented

        assertEquals(
            listOf("Perfil 2" to "573001234567", "Perfil 4" to "@Marisol116", "Perfil 5" to "573001234567"),
            rented.map { it.profileName to it.clientPhone }
        )
    }

    @Test
    fun `no se mezclan cuentas de otro correo ni de otra plataforma`() {
        val netflix = created.map { it.copy(clientName = "111") }
        val disney = profiles(2, platform = "Disney+ Premium", firstId = 100L)
            .withProviderRenewal(renewEveryDays = 10, startMillis = today)
            .map { it.copy(clientName = "222") }
        val other = profiles(1, email = "otra@correo.com", firstId = 200L).map { it.copy(clientName = "333") }

        val renewals = (netflix + disney + other).providerRenewals()

        // Primero la que vence antes; la que no tiene renovación no aparece.
        assertEquals(listOf("Disney+ Premium", "Netflix"), renewals.map { it.carrier.platform })
        assertEquals(listOf(setOf("222"), setOf("111")), renewals.map { r -> r.rented.map { it.clientName }.toSet() })
    }

    @Test
    fun `el correo se reconoce aunque cambien mayusculas o espacios`() {
        val accounts = listOf(
            created[0],
            created[1].copy(email = " Cuenta@Correo.com ", platform = "netflix", clientName = "111")
        )

        assertEquals(listOf("111"), accounts.providerRenewals().single().rented.map { it.clientName })
    }

    @Test
    fun `las cuentas sin correo no se juntan entre si`() {
        val accounts = profiles(2, email = "").map { it.renewedOn(today) }

        assertEquals(2, accounts.providerRenewals().size)
    }

    @Test
    fun `si los perfiles tienen fechas distintas se muestra la mas proxima`() {
        val accounts = listOf(
            created[0].renewedOn(today),
            created[1].renewedOn(daysFromToday(-20)),
            created[2].renewedOn(daysFromToday(-5))
        )

        assertEquals(created[1].id, accounts.providerRenewals().single().carrier.id)
    }

    // --- Editar renovación ---

    @Test
    fun `renovar con el proveedor solo cambia la fecha de la cuenta`() {
        val edited = created[0].copy(providerStartMillis = daysFromToday(30))

        assertTrue(created.withOtherRenewal(created[0], edited).isEmpty())
        assertEquals(listOf(edited), created.applyRenewalEdit(created[0], edited, includeOthers = false))
    }

    @Test
    fun `cambiar correo y contrasena vale para todos los perfiles de la cuenta`() {
        val others = profiles(2, platform = "Disney+ Premium", firstId = 100L)
        val edited = created[0].copy(email = "nueva@correo.com", password = "otra")

        val saved = (created + others).applyRenewalEdit(created[0], edited, includeOthers = false)

        assertEquals(created.map { it.id }, saved.map { it.id })
        assertTrue(saved.all { it.email == "nueva@correo.com" && it.password == "otra" })
        assertEquals(created.map { it.profileName }, saved.map { it.profileName })
        assertEquals(1, saved.providerRenewals().size)
    }

    @Test
    fun `lo que no se cambia queda como estaba en cada perfil`() {
        val accounts = listOf(created[0], created[1].copy(password = "distinta"))
        val edited = created[0].copy(email = "nueva@correo.com")

        val saved = accounts.applyRenewalEdit(created[0], edited, includeOthers = false)

        assertEquals(listOf("clave", "distinta"), saved.map { it.password })
    }

    @Test
    fun `dejar el correo o la contrasena en blanco no los borra de los demas perfiles`() {
        val edited = created[0].copy(email = "", password = "")

        assertEquals(listOf(edited), created.applyRenewalEdit(created[0], edited, includeOthers = false))
    }

    @Test
    fun `los perfiles con la misma fecha se renuevan juntos sin preguntar`() {
        val accounts = created.map { it.renewedOn(daysFromToday(-30)) }
        val edited = accounts[0].copy(providerStartMillis = today)

        assertTrue(accounts.withOtherRenewal(accounts[0], edited).isEmpty())
        val saved = accounts.applyRenewalEdit(accounts[0], edited, includeOthers = false)

        assertEquals(5, saved.size)
        assertEquals(30L, saved.providerRenewals().single().carrier.providerRemainingDays(now = today))
    }

    @Test
    fun `los perfiles con otra fecha solo cambian si se confirma`() {
        val accounts = listOf(
            created[0].renewedOn(daysFromToday(-30)),
            created[1].renewedOn(daysFromToday(-10)),
            created[2]
        )
        val edited = accounts[0].copy(providerStartMillis = today)

        assertEquals(listOf(accounts[1]), accounts.withOtherRenewal(accounts[0], edited))
        assertEquals(listOf(edited), accounts.applyRenewalEdit(accounts[0], edited, includeOthers = false))
        assertEquals(
            listOf(edited, accounts[1].renewedOn(today)),
            accounts.applyRenewalEdit(accounts[0], edited, includeOthers = true)
        )
    }

    @Test
    fun `no se pregunta si los demas ya tienen la fecha nueva`() {
        val accounts = listOf(created[0].renewedOn(daysFromToday(-30)), created[1].renewedOn(today))
        val edited = accounts[0].copy(providerStartMillis = today)

        assertTrue(accounts.withOtherRenewal(accounts[0], edited).isEmpty())
    }

    @Test
    fun `quitar los dias saca la cuenta de renovaciones`() {
        val accounts = created.map { it.renewedOn(today) }
        val edited = accounts[0].copy(renewEveryDays = 0)

        val saved = accounts.applyRenewalEdit(accounts[0], edited, includeOthers = false)

        assertTrue(saved.providerRenewals().isEmpty())
    }

    // --- Pausar o eliminar la cuenta ---

    @Test
    fun `pausar o eliminar una cuenta no incluye la de otra plataforma con el mismo correo`() {
        val disney = profiles(2, email = " Cuenta@correo.com", platform = "Disney+ Premium", firstId = 100L)

        assertEquals(created, (created + disney).profilesOfSameAccount(created[2]))
        assertEquals(disney, (created + disney).profilesOfSameAccount(disney[0]))
    }

    @Test
    fun `una cuenta sin correo va sola`() {
        val noEmail = profiles(2, email = "")

        assertEquals(listOf(noEmail[1]), noEmail.profilesOfSameAccount(noEmail[1]))
    }

    // --- Correo y contraseña desde Editar cuenta ---

    @Test
    fun `si cambian correo y contrasena los demas perfiles reciben los dos`() {
        val edited = created[0].copy(email = "nueva@correo.com", password = "otra")
        val differentPassword = created[2].copy(password = "vieja", clientName = "Ana")

        val synced = listOf(created[1], differentPassword).map { it.withLoginOf(created[0], edited) }

        assertEquals(
            listOf(
                created[1].copy(email = "nueva@correo.com", password = "otra"),
                differentPassword.copy(email = "nueva@correo.com", password = "otra")
            ),
            synced
        )
    }

    @Test
    fun `si solo cambia el correo cada perfil conserva su contrasena`() {
        val differentPassword = created[1].copy(password = "distinta")

        for (edited in listOf(created[0], created[0].copy(password = "")).map { it.copy(email = "nueva@correo.com") }) {
            assertEquals(
                differentPassword.copy(email = "nueva@correo.com"),
                differentPassword.withLoginOf(created[0], edited)
            )
        }
    }

    @Test
    fun `otra plataforma con su propia contrasena la conserva`() {
        val edited = created[0].copy(email = "nueva@correo.com", password = "otra")
        val (samePassword, ownPassword) = profiles(2, platform = "Disney+ Premium", firstId = 100L)
            .let { it[0] to it[1].copy(password = "solo disney") }

        assertEquals("otra", samePassword.withLoginOf(created[0], edited).password)
        assertEquals("solo disney", ownPassword.withLoginOf(created[0], edited).password)
        assertEquals("nueva@correo.com", ownPassword.withLoginOf(created[0], edited).email)
    }

    // --- A quién le toca el cambio y a quién hay que avisarle ---

    private val disney = profiles(2, platform = "Disney+ Premium", firstId = 100L)

    @Test
    fun `con otro correo se ofrecen todas las que tenian el anterior`() {
        val other = profiles(1, email = "otra@correo.com", firstId = 200L)
        val edited = created[0].copy(email = "nueva@correo.com")

        assertEquals(created.drop(1) + disney, (created + disney + other).sharingLoginOf(created[0], edited))
    }

    @Test
    fun `con solo otra contrasena se ofrecen los perfiles de esa cuenta`() {
        val edited = created[0].copy(password = "nueva")
        val alreadyChanged = created[4].copy(password = "nueva")

        assertEquals(created.subList(1, 4), (created.take(4) + alreadyChanged + disney).sharingLoginOf(created[0], edited))
    }

    @Test
    fun `si no cambio el correo ni la contrasena no se ofrece nada`() {
        listOf(
            created[0],
            created[0].copy(email = " CUENTA@correo.com "),
            created[0].copy(password = ""),
            created[0].copy(email = ""),
            created[0].copy(profileName = "Otro", clientName = "Ana"),
            // Con otra plataforma ya no es un perfil de esta cuenta: su contraseña no vale para las demás.
            created[0].copy(platform = "Max", password = "nueva")
        ).forEach { edited ->
            assertEquals(edited.toString(), emptyList<Account>(), (created + disney).sharingLoginOf(created[0], edited))
        }
    }

    @Test
    fun `se avisa a los que tienen cliente y les cambio el correo o la contrasena`() {
        val accounts = created.take(3).mapIndexed { i, account -> if (i < 2) account.copy(clientName = "Cliente $i") else account }

        val newPassword = accounts.map { it.copy(password = "nueva") }
        assertEquals(newPassword.take(2), accounts.withNewLoginIn(newPassword))
        val newEmail = accounts.map { it.copy(email = "nueva@correo.com") }
        assertEquals(newEmail.take(2), accounts.withNewLoginIn(newEmail))
        // Se alquiló al mismo tiempo que cambió.
        val rentedNow = accounts[2].copy(password = "nueva", clientName = "Ana")
        assertEquals(listOf(rentedNow), accounts.withNewLoginIn(listOf(rentedNow)))
    }

    @Test
    fun `sin datos nuevos para entrar no hay a quien avisar`() {
        val rented = created[0].copy(clientName = "Ana")

        listOf(
            rented.renewedOn(daysFromToday(5)),
            rented.copy(email = "Cuenta@Correo.com", pin = "1234"),
            rented.copy(password = ""),
            rented.copy(email = ""),
            rented.copy(id = 999L, password = "nueva")
        ).forEach { saved ->
            assertEquals(saved.toString(), emptyList<Account>(), listOf(rented).withNewLoginIn(listOf(saved)))
        }
    }

    // --- Perfiles que llegan de un respaldo ---

    @Test
    fun `el perfil que se suma a una cuenta con renovacion no trae otra`() {
        val older = created[4].copy(id = 0L).renewedOn(daysFromToday(-40))

        assertEquals(created[4].copy(id = 0L), older.joining(created.take(4)))
        // En una cuenta que no la tiene, o en otra cuenta, se queda con la suya.
        assertEquals(older, older.joining(created.drop(1)))
        assertEquals(older, older.joining(profiles(1, platform = "Disney+").map { it.renewedOn(today) }))
    }

    // --- Que la cuenta no desaparezca de Renovaciones ---

    @Test
    fun `al borrar el perfil que lleva la renovacion la hereda otro de la cuenta`() {
        val changes = renewalsToRestore(before = created, after = created.drop(1))

        assertEquals(listOf(created[1].renewedOn(today)), changes)
    }

    @Test
    fun `borrar un perfil sin renovacion o la cuenta entera no cambia nada`() {
        val others = profiles(3, email = "otra@correo.com", firstId = 100L)

        assertTrue(renewalsToRestore(before = created, after = created.dropLast(2)).isEmpty())
        assertTrue(renewalsToRestore(before = created + others, after = others).isEmpty())
    }

    @Test
    fun `no se hereda a otra plataforma aunque use el mismo correo`() {
        val disney = profiles(4, platform = "Disney+ Premium", firstId = 100L)

        assertTrue(renewalsToRestore(before = created + disney, after = disney).isEmpty())
    }

    @Test
    fun `si otro perfil ya tiene su propia renovacion no se toca`() {
        val accounts = listOf(created[0], created[1].renewedOn(daysFromToday(-5)), created[2])

        assertTrue(renewalsToRestore(before = accounts, after = accounts.drop(1)).isEmpty())
    }

    @Test
    fun `si la renovacion seguia la fecha del cliente se hereda esa misma fecha`() {
        val carrier = created[0].copy(providerStartMillis = 0L, startDateMillis = daysFromToday(-12))
        val sibling = created[1].copy(startDateMillis = daysFromToday(-3))

        val heir = renewalsToRestore(before = listOf(carrier, sibling), after = listOf(sibling)).single()

        assertEquals(18L, heir.providerRemainingDays(now = today))
        assertEquals(sibling.startDateMillis, heir.startDateMillis)
    }

    @Test
    fun `si se borran varias renovaciones de la cuenta se hereda la mas proxima`() {
        val accounts = listOf(created[0], created[1].renewedOn(daysFromToday(-20)), created[2])

        val heir = renewalsToRestore(before = accounts, after = accounts.drop(2)).single()

        assertEquals(10L, heir.providerRemainingDays(now = today))
    }

    @Test
    fun `si el perfil pasa a otro correo las dos cuentas quedan en renovaciones`() {
        val moved = created[0].copy(email = "nueva@correo.com")

        val changes = renewalsToRestore(before = created, after = listOf(moved) + created.drop(1))

        assertEquals(listOf(created[1].renewedOn(today)), changes)
    }

    @Test
    fun `si pasa a una cuenta que ya tiene su fecha vale la de esa cuenta`() {
        val other = profiles(2, email = "otra@correo.com", firstId = 100L)
            .withProviderRenewal(renewEveryDays = 30, startMillis = daysFromToday(-2))
        val moved = created[0].copy(email = "otra@correo.com")

        val changes = renewalsToRestore(before = created + other, after = listOf(moved) + created.drop(1) + other)

        assertEquals(
            listOf(created[1].renewedOn(today), moved.copy(renewEveryDays = 0, providerStartMillis = 0L)),
            changes
        )
    }

    @Test
    fun `si al pasarlo se le puso otra fecha la conserva`() {
        val other = profiles(2, email = "otra@correo.com", firstId = 100L)
            .withProviderRenewal(renewEveryDays = 30, startMillis = daysFromToday(-2))
        val moved = created[0].copy(email = "otra@correo.com").renewedOn(daysFromToday(3), everyDays = 15)

        val changes = renewalsToRestore(before = created + other, after = listOf(moved) + created.drop(1) + other)

        assertEquals(listOf(created[1].renewedOn(today)), changes)
    }

    @Test
    fun `si varios perfiles con fecha pasan juntos a un correo nuevo no la pierden`() {
        val accounts = created.take(4).map { it.renewedOn(daysFromToday(-it.id)) } + created[4]
        val moved = accounts.take(4).map { it.copy(email = "nueva@correo.com") }

        val changes = renewalsToRestore(before = accounts, after = moved + accounts[4])

        // Al que queda en la cuenta de antes le toca la más próxima de las que tenía.
        assertEquals(listOf(accounts[4].renewedOn(daysFromToday(-4))), changes)
    }

    @Test
    fun `si toda la cuenta cambia de correo la renovacion se va con ella`() {
        val moved = created.map { it.copy(email = "otra@correo.com") }

        assertTrue(renewalsToRestore(before = created, after = moved).isEmpty())
        assertEquals("otra@correo.com", moved.providerRenewals().single().carrier.email)
    }

    @Test
    fun `quitar la renovacion a mano no se la pasa a otro perfil`() {
        val cleared = created.map { it.copy(renewEveryDays = 0) }

        assertTrue(renewalsToRestore(before = created, after = cleared).isEmpty())
    }
}
