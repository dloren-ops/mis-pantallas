package com.dloren.mispantallas.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class AccountRepository(private val db: AppDatabase) {

    private val dao = db.accountDao()

    val accounts: Flow<List<Account>> = dao.observeAll()

    suspend fun getById(id: Long): Account? = dao.getById(id)

    suspend fun save(account: Account): Long {
        return if (account.id == 0L) {
            dao.insert(account)
        } else {
            updateAll(listOf(account))
            account.id
        }
    }

    /** Guarda juntos los cambios de varias cuentas ya existentes. */
    suspend fun updateAll(accounts: List<Account>) = dao.updateKeepingRenewals(accounts)

    /** Guarda la renovación de un alquiler con lo que pagó el cliente: quedan los dos o ninguno. */
    suspend fun renew(account: Account, payment: Payment?) {
        db.withTransaction {
            updateAll(listOf(account))
            payment?.let { db.paymentDao().insert(it) }
        }
    }

    suspend fun delete(account: Account) = deleteAll(listOf(account))

    suspend fun deleteAll(accounts: List<Account>) = dao.deleteKeepingRenewals(accounts)
}
