package com.dloren.mispantallas.data

import androidx.room.withTransaction
import com.dloren.mispantallas.util.BackupData

/** Junta y restaura todo lo que va en el respaldo (ver [com.dloren.mispantallas.util.AccountBackup]). */
class BackupRepository(private val db: AppDatabase) {

    suspend fun export(): BackupData = BackupData(
        accounts = db.accountDao().getAll(),
        pausedAccounts = db.pausedAccountDao().getAll(),
        savedCredentials = db.savedCredentialDao().getAll(),
        payments = db.paymentDao().getAll()
    )

    /**
     * Agrega el respaldo a lo que ya hay. Las cuentas siempre entran como filas nuevas
     * (como antes); las cuentas en pausa y los correos guardados que ya existen con el
     * mismo correo y contraseña no se duplican. Los pagos se enlazan a las cuentas
     * recién creadas; si su cuenta no viene en el respaldo, se descartan.
     */
    suspend fun import(data: BackupData) {
        db.withTransaction {
            val newIdByOldId = HashMap<Long, Long>()
            data.accounts.forEach { account ->
                val newId = db.accountDao().insert(account.copy(id = 0L))
                if (account.id != 0L) newIdByOldId[account.id] = newId
            }

            val existingPaused = db.pausedAccountDao().getAll().mapTo(HashSet()) { it.email to it.password }
            data.pausedAccounts
                .filter { (it.email to it.password) !in existingPaused }
                .forEach { db.pausedAccountDao().insert(it.copy(id = 0L)) }

            val existingSaved = db.savedCredentialDao().getAll().mapTo(HashSet()) { it.email to it.password }
            data.savedCredentials
                .filter { (it.email to it.password) !in existingSaved }
                .forEach { db.savedCredentialDao().insert(it.copy(id = 0L)) }

            data.payments.forEach { payment ->
                val accountId = newIdByOldId[payment.accountId] ?: return@forEach
                db.paymentDao().insert(payment.copy(id = 0L, accountId = accountId))
            }
        }
    }
}
