package com.dloren.mispantallas.data

import com.dloren.mispantallas.util.WhatsAppHelper
import java.text.Normalizer

/**
 * Quién tiene una pantalla: su nombre y su WhatsApp (número o @usuario). Puede faltar uno de los
 * dos; a quien no tiene WhatsApp guardado se le escribe eligiéndolo en los contactos de WhatsApp.
 */
data class Client(val name: String = "", val phone: String = "") {

    /** Cómo se muestra en las listas. */
    val label: String get() = name.ifBlank { phone }

    val isBlank: Boolean get() = name.isBlank() && phone.isBlank()
}

/** Un cliente con todas sus pantallas. [key] lo distingue de los demás de la lista. */
data class ClientScreens(val key: String, val client: Client, val accounts: List<Account>)

/**
 * El cliente que resulta de lo escrito en las casillas de nombre y WhatsApp. Un nombre solo en la
 * de WhatsApp (así se hacía cuando había una sola casilla) es un nombre, y al revés.
 */
fun clientFrom(name: String, phone: String): Client {
    val cleanName = name.trim()
    val cleanPhone = phone.trim()
    return when {
        cleanName.isEmpty() && !WhatsAppHelper.isContact(cleanPhone) -> Client(name = cleanPhone)
        cleanPhone.isEmpty() && WhatsAppHelper.isContact(cleanName) -> Client(phone = cleanName)
        else -> Client(cleanName, cleanPhone)
    }
}

/**
 * Las pantallas alquiladas, juntas por cliente. Un mismo WhatsApp escrito de dos formas es un solo
 * cliente; quien no tiene WhatsApp se reconoce por el nombre.
 */
fun List<Account>.byClient(): List<ClientScreens> {
    val rented = filter { it.isRented }
    val numbers = rented.map { it.client.digits }.filter { it.isNotEmpty() }.distinct()
    return rented
        .groupBy { it.client.keyAmong(numbers) }
        .map { (key, accounts) -> ClientScreens(key, accounts.commonClient(), accounts) }
}

/** Si son la misma persona: el mismo WhatsApp o, si a alguno le falta, el mismo nombre. */
internal fun Client.isSameAs(other: Client): Boolean = when {
    phone.isNotBlank() && other.phone.isNotBlank() -> contact == other.contact || isSameNumber(digits, other.digits)
    name.isNotBlank() && other.name.isNotBlank() -> name.simplified() == other.name.simplified()
    else -> isBlank && other.isBlank
}

/** Si la pantalla, que estaba como [old], pasó a un cliente que no la tenía. */
fun Account.hasNewClientSince(old: Account): Boolean = isRented && !client.isSameAs(old.client)

/**
 * Las demás pantallas del cliente de [original] que también cambian al guardar [edited] en su
 * lugar. Con otro nombre y el mismo WhatsApp, o si se le agrega el WhatsApp que le faltaba, sigue
 * siendo la misma persona y el cambio vale para todas las suyas. En los demás casos la pantalla
 * pasó a otro cliente y cambia solo esa.
 */
fun List<Account>.withClientOf(original: Account, edited: Account): List<Account> {
    val before = original.client
    val after = edited.client
    if (after == before || after.phone.isBlank() || !before.isSameAs(after)) return emptyList()
    val others = filter { it.id != original.id }
    return (others + original).byClient()
        .first { original in it.accounts }
        .accounts
        .filter { it.id != original.id && it.client != after }
        .map { it.withClient(after) }
}

/** Este cliente con el nombre que ya tiene en [known], si se dio solo su WhatsApp. */
fun Client.completedWith(known: List<Client>): Client =
    if (name.isBlank() && phone.isNotBlank()) {
        copy(name = known.firstOrNull { it.phone.isNotBlank() && it.isSameAs(this) }?.name.orEmpty())
    } else {
        this
    }

/** Los clientes que coinciden con lo que se va escribiendo, para elegirlos sin escribir el resto. */
fun List<Client>.suggestionsFor(query: String): List<Client> =
    if (query.isBlank()) {
        emptyList()
    } else {
        filter { it.matches(query) }
            .sortedWith(compareBy({ !it.name.simplified().startsWith(query.simplified()) }, { it.label.simplified() }))
            .take(MAX_SUGGESTIONS)
    }

/** Si lo que se busca está en el nombre o el WhatsApp del cliente, o en el correo de la cuenta. */
fun Account.matchesSearch(query: String): Boolean =
    query.isBlank() || email.contains(query.trim(), ignoreCase = true) || client.matches(query)

private fun Client.matches(query: String): Boolean {
    // Con letras no se busca por dígitos: "ana2@correo.com" saldría en todo número con un 2.
    val queryDigits = if (query.any { it.isLetter() }) "" else query.filter { it.isDigit() }
    return name.simplified().contains(query.simplified()) ||
        phone.contains(query.trim(), ignoreCase = true) ||
        (queryDigits.isNotEmpty() && phone.filter { it.isDigit() }.contains(queryDigits))
}

private const val MAX_SUGGESTIONS = 4

/** El código de país más largo tiene 3 dígitos. */
private const val MAX_COUNTRY_CODE_DIGITS = 3

/** El número sin espacios ni signos; vacío si el WhatsApp es un @usuario o no parece un número. */
private val Client.digits: String get() = WhatsAppHelper.extractPhoneDigits(phone).trimStart('0')

/** El WhatsApp sin lo que cambia de una forma de escribirlo a otra. */
private val Client.contact: String get() = digits.ifEmpty { phone.trim().lowercase() }

/**
 * Identifica al cliente entre los que tienen estos [numbers]. Un número sin el código del país
 * ("300 123 4567") se junta con el mismo que sí lo trae ("+57 300 123 4567"), salvo que en la lista
 * haya dos que terminen igual: ahí no se sabe de cuál es.
 */
private fun Client.keyAmong(numbers: List<String>): String = when {
    phone.isBlank() -> "nombre:${name.simplified()}"
    digits.isEmpty() -> "contacto:$contact"
    else -> numbers.singleOrNull { it.length > digits.length && isSameNumber(it, digits) } ?: digits
}

private fun isSameNumber(a: String, b: String): Boolean {
    val (short, long) = if (a.length <= b.length) a to b else b to a
    return short.isNotEmpty() && long.endsWith(short) && long.length - short.length <= MAX_COUNTRY_CODE_DIGITS
}

/**
 * El cliente de estas pantallas, que son todas suyas aunque no lo tengan escrito igual: el nombre
 * que más se repite y el número más completo, que es el que trae el código del país.
 */
private fun List<Account>.commonClient(): Client = Client(
    name = map { it.clientName }.filter { it.isNotBlank() }
        .groupingBy { it }.eachCount()
        .maxByOrNull { it.value }?.key.orEmpty(),
    phone = map { it.client }.maxBy { it.digits.length }.phone
)

private val ACCENTS = Regex("\\p{Mn}+")
private val SPACES = Regex("\\s+")

/** Para comparar nombres sin que importen las mayúsculas, las tildes ni los espacios de más. */
private fun String.simplified(): String =
    Normalizer.normalize(trim(), Normalizer.Form.NFD).replace(ACCENTS, "").replace(SPACES, " ").lowercase()
