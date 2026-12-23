package com.dloren.mispantallas.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Comprueba quién es cada cliente: cómo se lee lo escrito, cuándo dos son el mismo y cómo se lo busca. */
class ClientTest {

    private fun screen(id: Long, name: String = "", phone: String = "", email: String = "a@x.com") =
        Account(id = id, email = email, clientName = name, clientPhone = phone)

    // --- Lo que se escribe en las casillas ---

    @Test
    fun `el nombre y el whatsapp quedan cada uno en su lugar`() {
        assertEquals(Client("Marisol", "+57 300 123 4567"), clientFrom(" Marisol ", " +57 300 123 4567 "))
        assertEquals(Client(name = "Marisol"), clientFrom("Marisol", ""))
        assertEquals(Client(phone = "@Marisol116"), clientFrom("", "@Marisol116"))
        assertEquals(Client(), clientFrom(" ", ""))
    }

    @Test
    fun `si se escriben en la casilla del otro, se acomodan`() {
        assertEquals(Client(name = "Marisol Pérez"), clientFrom("", "Marisol Pérez"))
        assertEquals(Client(phone = "573001234567"), clientFrom("573001234567", ""))
        // Un nombre con el número al lado no se separa: sin el código del país, el chat no abriría.
        assertEquals(Client(name = "Juan 3001234567"), clientFrom("", "Juan 3001234567"))
        // Con las dos llenas no se adivina.
        assertEquals(Client("Marisol", "12345"), clientFrom("Marisol", "12345"))
    }

    @Test
    fun `una pantalla esta alquilada con el nombre, con el whatsapp o con los dos`() {
        assertTrue(screen(1, name = "Marisol").isRented)
        assertTrue(screen(1, phone = "573001234567").isRented)
        assertFalse(screen(1).isRented)
        assertFalse(screen(1, name = "Marisol", phone = "573001234567").withClient(Client()).isRented)
    }

    // --- Un cliente, todas sus pantallas ---

    @Test
    fun `el mismo numero escrito de otra forma es un solo cliente`() {
        val accounts = listOf(
            screen(1, phone = "300 123 4567"),
            screen(2, name = "Marisol", phone = "+57 300 123 4567"),
            screen(3, phone = "573001234567"),
            screen(4, phone = "0057 (300) 123-4567"),
            screen(5, phone = "573109999999"),
            screen(6)
        )

        val clients = accounts.byClient()

        assertEquals(listOf(listOf(1L, 2L, 3L, 4L), listOf(5L)), clients.map { c -> c.accounts.map { it.id } })
        assertEquals("Marisol", clients[0].client.name)
        // Con el código del país, que es con el que abre el chat.
        assertTrue(clients[0].client.phone.filter { it.isDigit() }.endsWith("573001234567"))
    }

    @Test
    fun `los nombres se comparan sin tildes ni mayusculas`() {
        val accounts = listOf(screen(1, name = "María José"), screen(2, name = "maria  jose"), screen(3, name = "María"))

        assertEquals(listOf(2, 1), accounts.byClient().map { it.accounts.size })
    }

    @Test
    fun `dos personas distintas no se juntan`() {
        val accounts = listOf(
            // Se llaman igual, con otro número.
            screen(1, name = "Juan", phone = "573001111111"),
            screen(2, name = "Juan", phone = "573002222222"),
            // Terminan igual pero son de dos países, y el que no trae código puede ser de cualquiera.
            screen(3, phone = "573005555555"),
            screen(4, phone = "523005555555"),
            screen(5, phone = "3005555555"),
            screen(6, phone = "@juan"),
            screen(7, phone = "@juana")
        )

        val clients = accounts.byClient()

        assertEquals(7, clients.size)
        assertEquals(7, clients.map { it.key }.distinct().size)
    }

    @Test
    fun `el nombre del cliente es el que mas se repite`() {
        val accounts = listOf(
            screen(1, name = "Mari", phone = "573001111111"),
            screen(2, phone = "573001111111"),
            screen(3, name = "Marisol", phone = "573001111111"),
            screen(4, name = "Marisol", phone = "573001111111")
        )

        assertEquals(Client("Marisol", "573001111111"), accounts.byClient().single().client)
    }

    // --- Cambios que valen para todas las pantallas del cliente ---

    private val marisol = listOf(
        screen(1, name = "Marisol", phone = "573001111111"),
        screen(2, phone = "300 111 1111"),
        screen(3, name = "Luis", phone = "573002222222"),
        screen(4)
    )

    @Test
    fun `ponerle nombre a un numero lo pone en todas las suyas`() {
        val named = marisol[1].withClient(Client("Marisol Pérez", "300 111 1111"))

        assertEquals(
            listOf(marisol[0].withClient(Client("Marisol Pérez", "300 111 1111"))),
            marisol.withClientOf(marisol[1], named)
        )
    }

    @Test
    fun `agregar el whatsapp que faltaba lo agrega en todas las suyas`() {
        val accounts = listOf(screen(1, name = "Ana"), screen(2, name = "ana"), screen(3, name = "Ana María"))
        val ana = Client("Ana", "573003333333")

        assertEquals(listOf(accounts[1].withClient(ana)), accounts.withClientOf(accounts[0], accounts[0].withClient(ana)))
    }

    @Test
    fun `si la pantalla pasa a otro cliente, las del anterior no cambian`() {
        val original = marisol[0]
        listOf(
            Client("Luis", "573002222222"), // Otro cliente.
            Client("Marisol", "573009999999"), // Con otro número puede ser otra Marisol.
            Client("Pedro"), // Sin número no se sabe si es la misma persona.
            Client() // Quedó libre.
        ).forEach { client ->
            assertEquals(client.toString(), emptyList<Account>(), marisol.withClientOf(original, original.withClient(client)))
        }
        // Un perfil libre que se alquila.
        assertEquals(emptyList<Account>(), marisol.withClientOf(marisol[3], marisol[3].withClient(Client("Marisol", "573001111111"))))
        // Cambió otra cosa.
        assertEquals(emptyList<Account>(), marisol.withClientOf(original, original.copy(password = "nueva")))
    }

    @Test
    fun `se sabe si la pantalla paso a otro cliente`() {
        val free = screen(1)
        val ana = screen(1, name = "Ana", phone = "573001111111")

        assertTrue(ana.hasNewClientSince(free))
        assertTrue(screen(1, name = "Luis", phone = "573002222222").hasNewClientSince(ana))
        listOf(ana, screen(1, name = "Ana Ruiz", phone = "+57 300 111 1111"), free).forEach { edited ->
            assertFalse(edited.toString(), edited.hasNewClientSince(ana))
        }
        assertFalse(free.copy(password = "nueva").hasNewClientSince(free))
    }

    // --- Elegir uno conocido ---

    private val known = marisol.byClient().map { it.client } + Client("Mario") + Client(phone = "@marisol")

    @Test
    fun `el numero de un cliente conocido trae su nombre`() {
        assertEquals(Client("Marisol", "+57 300 111 1111"), Client(phone = "+57 300 111 1111").completedWith(known))
        assertEquals(Client(phone = "573004444444"), Client(phone = "573004444444").completedWith(known))
        assertEquals(Client("Otra", "573001111111"), Client("Otra", "573001111111").completedWith(known))
        assertEquals(Client("Luis"), Client("Luis").completedWith(known))
    }

    @Test
    fun `mientras se escribe salen los que coinciden`() {
        assertEquals(listOf("Mario", "Marisol", "@marisol"), known.suggestionsFor("mari").map { it.label })
        assertEquals(listOf("Luis"), known.suggestionsFor("300 222").map { it.label })
        assertEquals(emptyList<Client>(), known.suggestionsFor(" "))
        assertEquals(emptyList<Client>(), known.suggestionsFor("zzz"))
    }

    // --- Buscador ---

    @Test
    fun `se busca por nombre, numero o correo`() {
        val account = screen(1, name = "María Peña", phone = "+57 300 123 4567", email = "cuenta1@correo.com")

        listOf("", " ", "maria", "PEÑA", "pena", "300123", "300 123", "+57", "cuenta1@", "CORREO").forEach {
            assertTrue(it, account.matchesSearch(it))
        }
        listOf("marta", "3109", "otra@correo.com", "cuenta2@correo.com").forEach {
            assertFalse(it, account.matchesSearch(it))
        }
    }
}
