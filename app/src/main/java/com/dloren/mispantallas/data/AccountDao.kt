package com.dloren.mispantallas.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    @Query("SELECT * FROM accounts ORDER BY (startDateMillis + durationDays * 86400000) ASC")
    fun observeAll(): Flow<List<Account>>

    @Query("SELECT * FROM accounts ORDER BY id ASC")
    suspend fun getAll(): List<Account>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Account?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: Account): Long

    @Update
    suspend fun updateAll(accounts: List<Account>)

    @Delete
    suspend fun deleteAll(accounts: List<Account>)

    /** Guarda cambios de cuentas ya existentes, sin perder renovaciones (ver [renewalsToRestore]). */
    @Transaction
    suspend fun updateKeepingRenewals(accounts: List<Account>) {
        val before = getAll()
        updateAll(accounts)
        updateAll(renewalsToRestore(before, getAll()))
    }

    /** Borra cuentas, sin perder la renovación de las que siguen (ver [renewalsToRestore]). */
    @Transaction
    suspend fun deleteKeepingRenewals(accounts: List<Account>) {
        val before = getAll()
        deleteAll(accounts)
        updateAll(renewalsToRestore(before, getAll()))
    }
}
