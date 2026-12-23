package com.dloren.mispantallas.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dloren.mispantallas.data.AutoBackupRepository
import com.dloren.mispantallas.util.NotificationHelper

/** Actualiza la copia automática al salir de la app; si no se puede, lo vuelve a intentar un rato. */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val progress = AutoBackupRepository(applicationContext).save()
        if (!progress.isFailing) {
            // Si se había avisado que no se podía guardar, ya no es cierto.
            NotificationHelper.notifyBackup(applicationContext, needsAttention = false)
            return Result.success()
        }
        // Después de varias, se intenta la próxima vez que se salga de la app y una vez al día.
        return if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "auto_backup"
        private const val MAX_RETRIES = 3

        /** Si la copia está desactivada no hace nada. */
        fun enqueue(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                // La que estaba esperando para reintentar no sigue esperando: se prueba ya.
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<AutoBackupWorker>().build()
            )
        }
    }
}
