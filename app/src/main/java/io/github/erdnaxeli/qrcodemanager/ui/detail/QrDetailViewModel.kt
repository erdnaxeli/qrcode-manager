package io.github.erdnaxeli.qrcodemanager.ui.detail

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.erdnaxeli.qrcodemanager.data.QrCodeEntity
import io.github.erdnaxeli.qrcodemanager.data.QrCodeRepository
import io.github.erdnaxeli.qrcodemanager.qr.QrCodeGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QrDetailUiState(
    val item: QrCodeEntity? = null,
    val bitmap: Bitmap? = null,
    val isLoading: Boolean = true,
    val isNotFound: Boolean = false,
    val renderError: Boolean = false,
    val isValueVisible: Boolean = false,
    val isDeleted: Boolean = false,
)

class QrDetailViewModel(
    private val qrId: Long,
    private val repository: QrCodeRepository,
    private val generator: QrCodeGenerator,
) : ViewModel() {
    private val _uiState = MutableStateFlow(QrDetailUiState())
    val uiState: StateFlow<QrDetailUiState> = _uiState.asStateFlow()

    private var lastRenderedValue: String? = null

    init {
        viewModelScope.launch {
            repository.observeById(qrId).collect { entity ->
                if (entity == null) {
                    _uiState.update { state ->
                        if (state.isDeleted) {
                            state
                        } else {
                            state.copy(
                                item = null,
                                bitmap = null,
                                isLoading = false,
                                isNotFound = true,
                                renderError = false,
                            )
                        }
                    }
                    return@collect
                }

                if (entity.value != lastRenderedValue) {
                    lastRenderedValue = entity.value
                    _uiState.update { it.copy(item = entity, isLoading = true, isNotFound = false) }
                    val generated = generator.generate(entity.value)
                    _uiState.update {
                        it.copy(
                            item = entity,
                            bitmap = generated,
                            isLoading = false,
                            isNotFound = false,
                            renderError = generated == null,
                        )
                    }
                } else {
                    _uiState.update { it.copy(item = entity, isLoading = false, isNotFound = false) }
                }
            }
        }
    }

    fun toggleValueVisibility() {
        _uiState.update { it.copy(isValueVisible = !it.isValueVisible) }
    }

    fun rename(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.rename(qrId, trimmed)
        }
    }

    fun delete() {
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleted = true) }
            repository.delete(qrId)
        }
    }

    companion object {
        fun factory(
            qrId: Long,
            repository: QrCodeRepository,
            generator: QrCodeGenerator,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return QrDetailViewModel(qrId, repository, generator) as T
            }
        }
    }
}
