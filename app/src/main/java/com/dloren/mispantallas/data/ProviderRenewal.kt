package com.dloren.mispantallas.data

/*
 * La renovación con el proveedor es de la cuenta (correo + plataforma), no de cada perfil: la
 * lleva uno solo de sus perfiles, el que tiene [Account.renewEveryDays]. Así en Renovaciones
 * cada cuenta aparece una vez, con los clientes que la usan, aunque tenga varios perfiles.
 */

/**
 * Una cuenta en Renovaciones: [carrier] es el perfil que lleva la renovación y [rented] son
 * todos los perfiles de la cuenta que ya tienen cliente.
 */
data class ProviderRenewal(val carrier: Account, val rented: List<Account>) {

    /** Cuántos clientes tienen vencido el alquiler de algún perfil de la cuenta. */
    fun expiredClients(now: Long = System.currentTimeMillis()): Int = countClients { it.isExpired(now) }

    /** Cuántos clientes tienen por vencer el alquiler de algún perfil de la cuenta. */
    fun dueSoonClients(now: Long = System.currentTimeMillis()): Int = countClients { it.isDueSoon(now) }

    /** Quien tiene varios perfiles de la cuenta es un solo cliente. */
    private fun countClients(condition: (Account) -> Boolean): Int =
        rented.filter(condition).byClient().size
}

/**
 * Las cuentas que hay que renovar con el proveedor, de la más próxima a vencer a la última.
 * Incluye las que no tienen clientes, porque al proveedor hay que pagarle igual. Si en una
 * cuenta hay perfiles con distinta fecha, se muestra la más próxima para no pasarla por alto.
 */
fun List<Account>.providerRenewals(): List<ProviderRenewal> =
    groupBy { it.providerAccountKey ?: it.id }
        .values
        .mapNotNull { profiles ->
            profiles
                .filter { it.renewEveryDays > 0 }
                .minWithOrNull(compareBy({ it.providerRemainingDays() }, { it.id }))
                ?.let { carrier ->
                    ProviderRenewal(carrier, profiles.filter { it.isRented }.sortedBy { it.id })
                }
        }
        .sortedBy { it.carrier.providerRemainingDays() }

/** Los perfiles de la misma cuenta del proveedor que [account], incluido él. */
fun List<Account>.profilesOfSameAccount(account: Account): List<Account> =
    filter { it.id == account.id || it.isSameProviderAccount(account) }

/**
 * Pone la renovación con el proveedor en el primero de estos perfiles nuevos, todos de una
 * misma cuenta. [startMillis] se guarda como fecha propia del proveedor: si siguiera a la del
 * alquiler, la cuenta regresiva se correría al asignarle un cliente al perfil.
 */
fun List<Account>.withProviderRenewal(renewEveryDays: Int, startMillis: Long): List<Account> =
    mapIndexed { index, account ->
        if (index == 0 && renewEveryDays > 0) {
            account.copy(renewEveryDays = renewEveryDays, providerStartMillis = startMillis)
        } else {
            account
        }
    }

/**
 * Los demás perfiles de la cuenta que tienen otra renovación y que, al cambiar [original] por
 * [edited], quedarían distintos. Vacío si la renovación no cambió.
 */
fun List<Account>.withOtherRenewal(original: Account, edited: Account): List<Account> =
    if (edited.hasSameRenewal(original)) {
        emptyList()
    } else {
        profilesOfSameAccount(original).filter {
            it.id != original.id && it.renewEveryDays > 0 &&
                !it.hasSameRenewal(original) && !it.hasSameRenewal(edited)
        }
    }

/**
 * Los perfiles a guardar cuando en "Editar renovación" se cambia [original] por [edited]. El
 * correo y la contraseña son de la cuenta, así que cambian en todos sus perfiles. La renovación
 * cambia en los que tenían la misma y, con [includeOthers], también en los que tenían otra.
 */
fun List<Account>.applyRenewalEdit(
    original: Account,
    edited: Account,
    includeOthers: Boolean
): List<Account> {
    val newEmail = edited.email.takeIf { it.isNotBlank() && it != original.email }
    val newPassword = edited.newPasswordSince(original)
    val renewalChanged = !edited.hasSameRenewal(original)
    val siblings = profilesOfSameAccount(original)
        .filter { it.id != original.id }
        .mapNotNull { sibling ->
            val withLogin = sibling.copy(
                email = newEmail ?: sibling.email,
                password = newPassword ?: sibling.password
            )
            val sharesRenewal = sibling.renewEveryDays > 0 &&
                (includeOthers || sibling.hasSameRenewal(original))
            val updated = if (renewalChanged && sharesRenewal) withLogin.withRenewalOf(edited) else withLogin
            updated.takeIf { it != sibling }
        }
    return listOf(edited) + siblings
}

/**
 * Las demás pantallas a las que les puede tocar también el correo o la contraseña que cambió de
 * [original] a [edited] en "Editar cuenta": con otro correo, todas las que tenían el anterior; con
 * solo otra contraseña, los perfiles de la misma cuenta que no la tienen todavía.
 */
fun List<Account>.sharingLoginOf(original: Account, edited: Account): List<Account> {
    val others = filter { it.id != original.id }
    return when {
        original.email.isBlank() || edited.email.isBlank() -> emptyList()
        !original.hasSameEmail(edited) -> others.filter { it.hasSameEmail(original) }
        edited.newPasswordSince(original) != null && edited.isSameProviderAccount(original) ->
            others.filter { it.isSameProviderAccount(original) && it.password != edited.password }
        else -> emptyList()
    }
}

/**
 * De las pantallas [saved], que en esta lista están como eran antes, las que tienen cliente y
 * quedaron con otro correo u otra contraseña: a esos clientes hay que mandarles los datos nuevos.
 */
fun List<Account>.withNewLoginIn(saved: List<Account>): List<Account> {
    val before = associateBy { it.id }
    return saved.filter { account ->
        val old = before[account.id]
        account.isRented && old != null &&
            ((account.email.isNotBlank() && !account.hasSameEmail(old)) || account.newPasswordSince(old) != null)
    }
}

/**
 * Cómo queda este perfil, que tenía el correo de [original], cuando en "Editar cuenta" se elige
 * pasarlo también al correo de [edited]. Si además cambió la contraseña, la nueva va en los
 * perfiles de la misma cuenta y en los de otra plataforma que tenían la misma; una plataforma con
 * contraseña propia conserva la suya.
 */
fun Account.withLoginOf(original: Account, edited: Account): Account {
    val sharedPassword = isSameProviderAccount(original) || password == original.password
    return copy(
        email = edited.email,
        password = edited.newPasswordSince(original)?.takeIf { sharedPassword } ?: password
    )
}

/** La contraseña que se le puso después de [original]; null si no cambió o se dejó en blanco. */
fun Account.newPasswordSince(original: Account): String? =
    password.takeIf { it.isNotBlank() && it != original.password }

/**
 * Este perfil al sumarlo a los de [existing]: si su cuenta ya tiene renovación ahí, vale esa y no
 * la que traía, que puede ser más vieja.
 */
fun Account.joining(existing: List<Account>): Account =
    if (existing.any { it.renewEveryDays > 0 && it.isSameProviderAccount(this) }) {
        copy(renewEveryDays = 0, providerStartMillis = 0L)
    } else {
        this
    }

/**
 * Evita que una cuenta desaparezca de Renovaciones porque el perfil que llevaba la renovación
 * se borró o pasó a otra cuenta (otro correo o plataforma). Compara los perfiles [before] y
 * [after] del cambio y devuelve los que hay que actualizar: si a la cuenta le quedan perfiles
 * y ninguno tiene renovación, la hereda el primero. El que se fue conserva la suya, salvo que
 * la cuenta a la que pasó ya tuviera otra: ahí vale la de esa cuenta.
 */
fun renewalsToRestore(before: List<Account>, after: List<Account>): List<Account> {
    val beforeById = before.associateBy { it.id }
    val afterById = after.associateBy { it.id }
    // Los que tienen renovación y ya eran de la cuenta en la que están.
    val settled = after.filter { account ->
        account.renewEveryDays > 0 && beforeById[account.id]?.isSameProviderAccount(account) == true
    }
    return before
        .filter { it.renewEveryDays > 0 && afterById[it.id]?.isSameProviderAccount(it) != true }
        .sortedBy { it.providerRemainingDays() }
        .flatMap { carrier ->
            val remaining = after.filter { it.isSameProviderAccount(carrier) }
            val heir = remaining.firstOrNull()?.takeIf { remaining.none { it.renewEveryDays > 0 } }
            val replaced = afterById[carrier.id]?.takeIf { moved ->
                moved.hasSameRenewal(carrier) && settled.any { it.isSameProviderAccount(moved) }
            }
            listOfNotNull(
                heir?.withRenewalOf(carrier),
                replaced?.copy(renewEveryDays = 0, providerStartMillis = 0L)
            )
        }
        .distinctBy { it.id }
}

/** Identifica la cuenta del proveedor de este perfil; null si no tiene correo. */
private val Account.providerAccountKey: Pair<String, String>?
    get() = if (email.isBlank()) null else email.trim().lowercase() to platform.trim().lowercase()

private fun Account.hasSameEmail(other: Account): Boolean = email.trim().equals(other.email.trim(), ignoreCase = true)

internal fun Account.isSameProviderAccount(other: Account): Boolean =
    providerAccountKey != null && providerAccountKey == other.providerAccountKey

private fun Account.hasSameRenewal(other: Account): Boolean {
    val now = System.currentTimeMillis()
    return renewEveryDays == other.renewEveryDays &&
        providerRemainingDays(now) == other.providerRemainingDays(now)
}

/** Copia la renovación de [other], fijando su fecha aunque en [other] siguiera a la del alquiler. */
private fun Account.withRenewalOf(other: Account): Account = copy(
    renewEveryDays = other.renewEveryDays,
    providerStartMillis = if (other.providerStartMillis > 0) other.providerStartMillis else other.startDateMillis
)
