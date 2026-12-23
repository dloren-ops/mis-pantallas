package com.dloren.mispantallas.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dloren.mispantallas.data.AppDatabase
import com.dloren.mispantallas.data.AppSettingsPreferences
import com.dloren.mispantallas.data.AutoBackupRepository
import com.dloren.mispantallas.data.LicensePreferences
import com.dloren.mispantallas.data.LicenseRepository
import com.dloren.mispantallas.data.licenseEndingAt
import com.dloren.mispantallas.data.providerRenewals
import com.dloren.mispantallas.util.NotificationHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Revisa una vez al día las pantallas alquiladas y las renovaciones con el proveedor, y avisa
 * si alguna vence pronto o ya venció. Al revendedor también le avisa si le vence la licencia.
 * De paso revisa la copia automática, y avisa si lleva un tiempo sin poder guardarse.
 */
class RenewalReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val accounts = AppDatabase.getInstance(applicationContext).accountDao().observeAll().first()
        val thresholdDays = AppSettingsPreferences(applicationContext).reminderDays.first()
        val rentalsDue = accounts.filter { it.isRented && it.remainingDays() <= thresholdDays }
        // Igual que en Renovaciones: una vez por cuenta, y aunque todavía no tenga clientes.
        val providersDue = accounts.providerRenewals()
            .map { it.carrier }
            .filter { (it.providerRemainingDays() ?: Long.MAX_VALUE) <= thresholdDays }
        NotificationHelper.notifyRentals(applicationContext, rentalsDue)
        NotificationHelper.notifyProviders(applicationContext, providersDue)
        // Al final, porque puede esperar a internet.
        NotificationHelper.notifyLicense(applicationContext, findLicenseEnding())
        // Aunque no haya cambios: una vez al día se mira que la copia siga en su archivo.
        val backup = AutoBackupRepository(applicationContext).save()
        NotificationHelper.notifyBackup(applicationContext, needsAttention = backup.needsAttention())
        return Result.success()
    }

    /** Cuándo vence la licencia si está por vencer. El administrador no tiene. */
    private suspend fun findLicenseEnding(): Long? {
        if (FirebaseAuth.getInstance().currentUser != null) return null
        val prefs = LicensePreferences(applicationContext)
        val code = prefs.readCachedCode() ?: return null
        return licenseEndingAt(prefs.readCachedExpiresAt() ?: 0L, prefs.deviceId) {
            runCatching {
                withTimeoutOrNull(LICENSE_TIMEOUT_MILLIS) { LicenseRepository().fetchByCode(code) }
            }.getOrNull()
        }
    }

    private companion object {
        /** Cuánto se espera a internet para saber si la licencia ya se renovó. */
        const val LICENSE_TIMEOUT_MILLIS = 15_000L
    }
}
