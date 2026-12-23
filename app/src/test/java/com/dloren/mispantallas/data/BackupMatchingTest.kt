package com.dloren.mispantallas.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Comprueba qué se agrega al abrir un respaldo en un teléfono que ya tiene pantallas. */
class BackupMatchingTest {

    private val day = 86_400_000L

    private fun screen(
        id: Long,
        profile: String,
        client: String = "",
        email: String = "cuenta@correo.com",
        platform: String = "Netflix"
    ) = Account(
        id = id,
        platform = platform,
        email = email,
        password = "clave",
        profileName = profile,
        pin = "1234",
        startDateMillis = 100 * day
    ).withClient(clientFrom(name = "", phone = client))

    private val backup = listOf(
        screen(1, "Perfil 1", client = "573001111111"),
        screen(2, "Perfil 2", client = "Ana"),
        screen(3, "Perfil 3"),
        screen(4, "Perfil 1", client = "573001111111", platform = "Disney+"),
        screen(5, "Perfil 1", client = "Luis", email = "otra@correo.com")
    )

    /** Las mismas pantallas, guardadas en el teléfono con otros id. */
    private val phone = backup.map { it.copy(id = it.id + 50) }

    @Test
    fun `en un telefono vacio entra todo tal cual`() {
        assertEquals(backup, backup.missingFrom(emptyList()))
    }

    @Test
    fun `si ya estan todas no se agrega ninguna`() {
        assertTrue(backup.missingFrom(phone).isEmpty())
        assertTrue(backup.missingFrom(phone.reversed()).isEmpty())
    }

    @Test
    fun `se agregan solo las que faltan`() {
        assertEquals(listOf(backup[1], backup[3]), backup.missingFrom(phone - setOf(phone[1], phone[3])))
    }

    @Test
    fun `una renovada o con otra contrasena sigue siendo la misma`() {
        val renewed = phone.map {
            it.copy(startDateMillis = it.startDateMillis + 30 * day, password = "nueva", pin = "9999", price = 15000.0)
        }

        assertTrue(backup.missingFrom(renewed).isEmpty())
    }

    @Test
    fun `una que cambio de cliente o quedo libre sigue siendo la misma`() {
        val changed = listOf(phone[0].copy(clientName = "Sara"), phone[1].copy(clientName = "")) + phone.drop(2)

        assertTrue(backup.missingFrom(changed).isEmpty())
    }

    @Test
    fun `una de un respaldo viejo se reconoce aunque ya se le haya puesto nombre o numero al cliente`() {
        val named = listOf(
            phone[0].withClient(Client("Marta", "+57 300 111 1111")),
            phone[1].withClient(Client("Ana", "573002222222"))
        ) + phone.drop(2)

        assertTrue(backup.missingFrom(named).isEmpty())
        // También si además cambió el nombre del perfil.
        assertTrue(backup.missingFrom(named.map { it.copy(profileName = "Otro") }).isEmpty())
    }

    @Test
    fun `dos perfiles iguales de clientes distintos no se confunden`() {
        val saved = listOf(screen(1, "", client = "573001111111"), screen(2, "", client = "573002222222"))

        assertEquals(listOf(saved[1]), saved.missingFrom(listOf(saved[0].copy(id = 50))))
    }

    @Test
    fun `una con otro nombre de perfil sigue siendo la misma si tiene el mismo cliente`() {
        val renamed = listOf(phone[0].copy(profileName = "Carlos")) + phone.drop(1)

        assertTrue(backup.missingFrom(renamed).isEmpty())
    }

    @Test
    fun `un perfil libre que ya se alquilo con otro nombre no se vuelve a ofrecer`() {
        val sold = phone.map { if (it.id == 53L) it.copy(profileName = "Pedro", clientName = "Pedro") else it }

        assertTrue(backup.missingFrom(sold).isEmpty())
    }

    @Test
    fun `si no se sabe si es la misma no se pierde el cliente`() {
        // En el teléfono la cuenta tiene un solo perfil, con otro nombre y otro cliente.
        val other = listOf(screen(50, "Marta", client = "Marta"))

        assertEquals(listOf(1L, 2L, 4L, 5L), backup.missingFrom(other).map { it.id })
    }

    @Test
    fun `el correo se reconoce aunque cambien mayusculas o espacios`() {
        val typed = phone.map { it.copy(email = " ${it.email.uppercase()} ", platform = it.platform.lowercase()) }

        assertTrue(backup.missingFrom(typed).isEmpty())
    }

    @Test
    fun `cada una del telefono cuenta una sola vez`() {
        // Quien tiene dos pantallas de la misma cuenta, sin nombre de perfil.
        val twice = listOf(screen(1, "", client = "Ana"), screen(2, "", client = "Ana"))

        assertEquals(1, twice.missingFrom(listOf(screen(50, "", client = "Ana"))).size)
        assertTrue(twice.missingFrom(listOf(screen(50, "", client = "Ana"), screen(51, ""))).isEmpty())
    }

    @Test
    fun `las que no tienen correo solo son la misma con el mismo perfil y cliente`() {
        val saved = listOf(screen(1, "Perfil 1", client = "Ana", email = ""), screen(2, "Perfil 1", client = "Luis", email = ""))
        val current = listOf(screen(50, "Perfil 1", client = "Ana", email = "").copy(startDateMillis = 130 * day))

        assertEquals(listOf(saved[1]), saved.missingFrom(current))
    }

    // --- Cuentas en pausa ---

    @Test
    fun `el mismo correo en pausa en dos plataformas son dos cuentas`() {
        val netflix = PausedAccount(id = 1, email = "cuenta@correo.com", password = "clave", note = "Netflix")
        val disney = netflix.copy(id = 2, note = "Disney+")

        assertEquals(listOf(netflix, disney), listOf(netflix, disney).missingFrom(emptyList()))
        assertEquals(listOf(disney), listOf(netflix, disney).missingFrom(listOf(netflix.copy(id = 50))))
        assertEquals(listOf(netflix), listOf(netflix, disney).missingFrom(listOf(disney.copy(id = 50))))
    }

    @Test
    fun `una en pausa a la que le cambiaron la nota no se repite`() {
        val saved = PausedAccount(id = 1, email = "cuenta@correo.com", password = "clave", note = "Netflix")

        assertTrue(listOf(saved).missingFrom(listOf(saved.copy(id = 50, note = "Netflix, pagar el 5"))).isEmpty())
        assertEquals(listOf(saved), listOf(saved).missingFrom(listOf(saved.copy(id = 50, password = "otra"))))
    }
}
