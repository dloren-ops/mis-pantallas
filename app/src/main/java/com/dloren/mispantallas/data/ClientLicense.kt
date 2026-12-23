package com.dloren.mispantallas.data

import com.dloren.mispantallas.util.DAYS_PER_MONTH
import com.dloren.mispantallas.util.DateUtils
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/**
 * Licencia de una instalación de la app entregada a un revendedor/cliente.
 * Se persiste en Firestore bajo "clients/{code}" (el id del documento es [code]).
 */
data class ClientLicense(
    val code: String = "",
    val name: String = "",
    val phone: String = "",
    val createdAtMillis: Long = 0L,
    val activatedAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val notes: String = "",
    val boundDeviceId: String = ""
) {
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean = now > expiresAtMillis
}

/** Desde cuántos días antes se le avisa al revendedor que su licencia va a vencer. */
private const val LICENSE_WARNING_DAYS = 5L

/**
 * Hasta cuándo queda la licencia si se le suman [months] meses: se suman a su vencimiento actual
 * o, si ya venció o nunca se activó, cuentan desde ahora.
 */
fun ClientLicense.expiryAfter(months: Int, now: Long = System.currentTimeMillis()): Long =
    maxOf(expiresAtMillis, now) + TimeUnit.DAYS.toMillis(months * DAYS_PER_MONTH.toLong())

/** Días de calendario que faltan para que venza la licencia: 0 si vence hoy, negativo si ya pasó. */
fun licenseDaysLeft(expiresAtMillis: Long, now: Long = System.currentTimeMillis()): Long =
    ChronoUnit.DAYS.between(DateUtils.toLocalDate(now), DateUtils.toLocalDate(expiresAtMillis))

/** Si la licencia está por vencer y hay que avisarlo. Ya vencida no: la app muestra otro aviso. */
fun isLicenseEnding(expiresAtMillis: Long, now: Long = System.currentTimeMillis()): Boolean =
    now <= expiresAtMillis && licenseDaysLeft(expiresAtMillis, now) <= LICENSE_WARNING_DAYS

/**
 * Cuándo vence la licencia del teléfono [deviceId] si hay que avisarlo; null si no. Lo que quedó
 * guardado ([cachedExpiresAt]) puede ser viejo, así que antes de avisar se mira en internet con
 * [fetch]: el administrador pudo renovarla sin que la app se haya vuelto a abrir. Si [fetch] no
 * consigue respuesta, vale lo guardado.
 */
internal suspend fun licenseEndingAt(
    cachedExpiresAt: Long,
    deviceId: String,
    now: Long = System.currentTimeMillis(),
    fetch: suspend () -> ClientLicense?
): Long? {
    if (!isLicenseEnding(cachedExpiresAt, now)) return null
    val license = fetch() ?: return cachedExpiresAt
    // El administrador cerró la sesión de este teléfono: al abrirse, la app vuelve a pedir el código.
    if (license.boundDeviceId != deviceId) return null
    return license.expiresAtMillis.takeIf { isLicenseEnding(it, now) }
}
