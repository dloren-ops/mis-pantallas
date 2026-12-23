package com.dloren.mispantallas.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dloren.mispantallas.data.AppDatabase
import com.dloren.mispantallas.data.AppSettingsPreferences
import com.dloren.mispantallas.data.providerRenewals
import com.dloren.mispantallas.util.NotificationHelper
import kotlinx.coroutines.flow.first

/**
 * Revisa una vez al día las pantallas alquiladas y las renovaciones con el proveedor, y avisa
 * si alguna vence pronto o ya venció.
 */
class RenewalReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val accounts = AppDatabase.getInstance(applicationContext).accountDao().observeAll().first()
        val thresholdDays = AppSettingsPreferences(applicationContext).reminderDays.first()
        val rentalsDue = accounts.filter { it.clientPhone.isNotBlank() && it.remainingDays() <= thresholdDays }
        // Igual que en Renovaciones: una vez por cuenta, y aunque todavía no tenga clientes.
        val providersDue = accounts.providerRenewals()
            .map { it.carrier }
            .filter { (it.providerRemainingDays() ?: Long.MAX_VALUE) <= thresholdDays }
        NotificationHelper.notifyRentals(applicationContext, rentalsDue)
        NotificationHelper.notifyProviders(applicationContext, providersDue)
        return Result.success()
    }
}
