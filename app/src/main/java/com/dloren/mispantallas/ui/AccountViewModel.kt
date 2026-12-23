package com.dloren.mispantallas.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dloren.mispantallas.data.Account
import com.dloren.mispantallas.data.AccountRepository
import com.dloren.mispantallas.data.AppDatabase
import com.dloren.mispantallas.data.BackupRepository
import com.dloren.mispantallas.data.ImportResult
import com.dloren.mispantallas.data.Payment
import com.dloren.mispantallas.util.BackupData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AccountViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = AccountRepository(AppDatabase.getInstance(app))

    private val backupRepository = BackupRepository(AppDatabase.getInstance(app))

    val accounts: StateFlow<List<Account>> = repository.accounts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    suspend fun getAccount(id: Long): Account? = repository.getById(id)

    /** Cuenta recibida por "Compartir" pendiente de prellenar en el formulario. */
    var sharedDraft: Account? = null
        private set

    fun setSharedDraft(account: Account?) {
        sharedDraft = account
    }

    fun consumeSharedDraft(): Account? {
        val draft = sharedDraft
        sharedDraft = null
        return draft
    }

    fun save(account: Account, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.save(account)
            onSaved(id)
        }
    }

    /** Guarda juntas varias cuentas ya existentes y al terminar llama a [onSaved] (en el hilo principal). */
    fun saveAll(accounts: List<Account>, onSaved: () -> Unit = {}) {
        if (accounts.isEmpty()) return
        viewModelScope.launch {
            repository.updateAll(accounts)
            onSaved()
        }
    }

    /** Guarda la renovación de un alquiler y, si el cliente pagó, su [payment]. */
    fun renew(account: Account, payment: Payment?, onSaved: () -> Unit) {
        viewModelScope.launch {
            repository.renew(account, payment)
            onSaved()
        }
    }

    fun delete(account: Account) {
        viewModelScope.launch { repository.delete(account) }
    }

    fun deleteAll(accounts: List<Account>) {
        if (accounts.isEmpty()) return
        viewModelScope.launch { repository.deleteAll(accounts) }
    }

    /** Todo lo que va en el respaldo: cuentas, cuentas en pausa, correos guardados y pagos. */
    suspend fun exportBackup(): BackupData = backupRepository.export()

    /** Restaura un respaldo: agrega lo que falta y deja como está lo que ya hay. */
    fun importBackup(data: BackupData, onDone: (ImportResult) -> Unit) {
        viewModelScope.launch { onDone(backupRepository.import(data)) }
    }

    /** Inserta cuentas nuevas (p. ej. perfiles generados en bloque), siempre como filas nuevas. */
    fun importAccounts(imported: List<Account>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            imported.forEach { repository.save(it.copy(id = 0L)) }
            onDone()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(
                modelClass: Class<T>,
                extras: androidx.lifecycle.viewmodel.CreationExtras
            ): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as Application
                return AccountViewModel(app) as T
            }
        }
    }
}
