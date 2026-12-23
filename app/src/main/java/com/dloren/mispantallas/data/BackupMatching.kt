package com.dloren.mispantallas.data

/*
 * Al abrir un respaldo en un teléfono que ya tiene datos, solo se agrega lo que falta. Una pantalla
 * puede haber cambiado desde que se hizo el respaldo (otra fecha, otro cliente, otro nombre de
 * perfil) y seguir siendo la misma, así que no basta con comparar todos los datos.
 */

/**
 * Cuándo una pantalla del respaldo (`saved`) es una del teléfono (`current`), de lo más seguro a lo
 * menos. Si tenía cliente y queda la duda, se agrega: una de más se ve y se borra, una de menos no
 * se nota.
 */
private val sameScreenRules: List<(saved: Account, current: Account) -> Boolean> = listOf(
    // No cambió nada.
    { saved, current -> saved == current.copy(id = saved.id) },
    { saved, current -> saved.isSameScreen(current) && saved.pin isLike current.pin },
    { saved, current -> saved.isSameScreen(current) },
    // Es de otro cliente, o quedó libre.
    { saved, current ->
        saved.isSameProviderAccount(current) && saved.profileName.isNotBlank() &&
            saved.profileName isLike current.profileName
    },
    // Le cambiaron el nombre al perfil.
    { saved, current ->
        saved.isSameProviderAccount(current) && saved.clientPhone.isNotBlank() &&
            saved.clientPhone isLike current.clientPhone
    },
    // Los perfiles no tienen nombre y el cliente se fue.
    { saved, current ->
        saved.isSameProviderAccount(current) && saved.profileName isLike current.profileName &&
            current.clientPhone.isBlank()
    },
    // Estaba libre y en la cuenta hay una sin reconocer: es esa, con otro nombre. Agregarla sería
    // ofrecer como libre un perfil que ya se alquiló.
    { saved, current -> saved.isSameProviderAccount(current) && saved.clientPhone.isBlank() }
)

/**
 * Cuándo una cuenta en pausa del respaldo es una del teléfono. El mismo correo y la misma
 * contraseña pueden estar en pausa en dos plataformas; la nota dice cuál es cada una.
 */
private val samePausedAccountRules: List<(saved: PausedAccount, current: PausedAccount) -> Boolean> = listOf(
    { saved, current -> saved.hasSameLogin(current) && saved.note isLike current.note },
    { saved, current -> saved.hasSameLogin(current) }
)

/** Las pantallas de este respaldo que no están en [existing]. */
fun List<Account>.missingFrom(existing: List<Account>): List<Account> =
    withoutMatchIn(existing, sameScreenRules)

/** Las cuentas en pausa de este respaldo que no están en [existing]. */
@JvmName("missingPausedAccountsFrom")
fun List<PausedAccount>.missingFrom(existing: List<PausedAccount>): List<PausedAccount> =
    withoutMatchIn(existing, samePausedAccountRules)

/**
 * Lo que no se reconoce en [existing] con ninguna de las [rules], que se prueban en orden. Cada uno
 * de [existing] cuenta una sola vez: si aquí hay dos iguales y allá hay uno, falta el otro.
 */
private fun <T> List<T>.withoutMatchIn(existing: List<T>, rules: List<(T, T) -> Boolean>): List<T> {
    val unmatched = existing.toMutableList()
    return rules.fold(this) { missing, isSame ->
        missing.filter { saved ->
            val index = unmatched.indexOfFirst { current -> isSame(saved, current) }
            if (index >= 0) unmatched.removeAt(index)
            index < 0
        }
    }
}

/** Misma cuenta, mismo perfil y mismo cliente. Sirve también para las que no tienen correo. */
private fun Account.isSameScreen(other: Account): Boolean =
    email isLike other.email && platform isLike other.platform &&
        profileName isLike other.profileName && clientPhone isLike other.clientPhone

private fun PausedAccount.hasSameLogin(other: PausedAccount): Boolean =
    email isLike other.email && password == other.password

private infix fun String.isLike(other: String): Boolean = trim().equals(other.trim(), ignoreCase = true)
