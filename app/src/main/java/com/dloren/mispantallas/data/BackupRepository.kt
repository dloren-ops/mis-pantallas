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

    /** De un respaldo, lo que no está en el teléfono: es lo que agrega [import]. */
    suspend fun missing(data: BackupData): BackupData {
        val accounts = data.accounts.missingFrom(db.accountDao().getAll())
        val accountIds = accounts.mapTo(HashSet()) { it.id }.apply { remove(0L) }
        val existingSaved = db.savedCredentialDao().getAll().mapTo(HashSet()) { it.email to it.password }
        return BackupData(
            accounts = accounts,
            pausedAccounts = data.pausedAccounts.missingFrom(db.pausedAccountDao().getAll()),
            savedCredentials = data.savedCredentials.filter { (it.email to it.password) !in existingSaved },
            payments = data.payments.filter { it.accountId in accountIds }
        )
    }

    /**
     * Agrega del respaldo lo que falta en el teléfono. Las cuentas que ya están (ver
     * [missingFrom]) se quedan como están, con sus pagos, aunque el respaldo traiga otros datos;
     * las cuentas en pausa y los correos guardados tampoco se duplican. Del respaldo solo entran
     * los pagos de las cuentas recién creadas, enlazados a ellas.
     */
    suspend fun import(data: BackupData): ImportResult =
        db.withTransaction {
            val existing = db.accountDao().getAll()
            val missing = missing(data)
            val newIdByOldId = missing.accounts.associate { account ->
                account.id to db.accountDao().insert(account.joining(existing).copy(id = 0L))
            }
            missing.pausedAccounts.forEach { db.pausedAccountDao().insert(it.copy(id = 0L)) }
            missing.savedCredentials.forEach { db.savedCredentialDao().insert(it.copy(id = 0L)) }
            missing.payments.forEach { payment ->
                db.paymentDao().insert(payment.copy(id = 0L, accountId = newIdByOldId.getValue(payment.accountId)))
            }
            ImportResult(added = missing.accounts.size, alreadyThere = data.accounts.size - missing.accounts.size)
        }
}
