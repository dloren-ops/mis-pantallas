package com.dloren.mispantallas.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dloren.mispantallas.data.AutoBackupRepository
import com.dloren.mispantallas.data.AutoBackupState
import com.dloren.mispantallas.util.BackupData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AutoBackupViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = AutoBackupRepository(app)

    /** null mientras se lee del teléfono. */
    val state: StateFlow<AutoBackupState?> = repository.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _isWorking = MutableStateFlow(false)
    val isWorking: StateFlow<Boolean> = _isWorking.asStateFlow()

    /**
     * Mira si el archivo elegido ya tiene una copia con datos que no están en el teléfono: si la
     * hay va a [onOtherData], para recuperarla antes de escribir encima; si no, empieza.
     */
    fun choose(uri: Uri, onOtherData: (BackupData) -> Unit, onStarted: (Boolean) -> Unit) = work {
        val other = repository.otherDataIn(uri)
        if (other != null) onOtherData(other) else onStarted(repository.start(uri))
    }

    fun start(uri: Uri, onStarted: (Boolean) -> Unit) = work { onStarted(repository.start(uri)) }

    fun saveNow(onDone: (isSaved: Boolean) -> Unit) = work {
        onDone(!repository.save(checkNow = true).isFailing)
    }

    fun stop() = work { repository.stop() }

    private fun work(block: suspend () -> Unit) {
        viewModelScope.launch {
            _isWorking.value = true
            try {
                block()
            } finally {
                _isWorking.value = false
            }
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
                return AutoBackupViewModel(app) as T
            }
        }
    }
}
