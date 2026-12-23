package com.dloren.mispantallas.data

import androidx.room.withTransaction
import com.dloren.mispantallas.util.BackupData

/** Cuántas pantallas de un respaldo se agregaron y cuántas ya estaban en el teléfono. */
data class ImportResult(val added: Int, val alreadyThere: Int)

/** Junta y restaura todo lo que va en el respaldo (ver [com.dloren.mispantallas.util.AccountBackup]). */
class BackupRepository(private val db: AppDatabase) {

    suspend fun export(): BackupData = BackupData(
        accounts = db.accountDao().getAll(),
        pausedAccounts = db.pausedAccountDao().getAll(),
        savedCredentials = db.savedCredentialDao().getAll(),
        payments = db.paymentDao().getAll()
    )

    /**
     * Agrega del respaldo lo que falta en el teléfono. Las cuentas que ya están (ver
     * [missingFrom]) se quedan como están, con sus pagos, aunque el respaldo traiga otros datos;
     * las cuentas en pausa y los correos guardados tampoco se duplican. Del respaldo solo entran
     * los pagos de las cuentas recién creadas, enlazados a ellas.
     */
    suspend fun import(data: BackupData): ImportResult =
        db.withTransaction {
            val existing = db.accountDao().getAll()
            val missing = data.accounts.missingFrom(existing)
            val newIdByOldId = HashMap<Long, Long>()
            missing.forEach { account ->
                val newId = db.accountDao().insert(account.joining(existing).copy(id = 0L))
                if (account.id != 0L) newIdByOldId[account.id] = newId
            }

            data.pausedAccounts
                .missingFrom(db.pausedAccountDao().getAll())
                .forEach { db.pausedAccountDao().insert(it.copy(id = 0L)) }

            val existingSaved = db.savedCredentialDao().getAll().mapTo(HashSet()) { it.email to it.password }
            data.savedCredentials
                .filter { (it.email to it.password) !in existingSaved }
                .forEach { db.savedCredentialDao().insert(it.copy(id = 0L)) }

            data.payments.forEach { payment ->
                val accountId = newIdByOldId[payment.accountId] ?: return@forEach
                db.paymentDao().insert(payment.copy(id = 0L, accountId = accountId))
            }

            ImportResult(added = missing.size, alreadyThere = data.accounts.size - missing.size)
        }
}
