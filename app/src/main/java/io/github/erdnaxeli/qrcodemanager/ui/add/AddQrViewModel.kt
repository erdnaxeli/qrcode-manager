package io.github.erdnaxeli.qrcodemanager.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.erdnaxeli.qrcodemanager.data.QrCodeRepository
import io.github.erdnaxeli.qrcodemanager.qr.DecodeResult
import io.github.erdnaxeli.qrcodemanager.qr.QrCodeImageDecoder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class InputSource {
    TEXT,
    IMAGE,
}

enum class AddQrError {
    EMPTY_NAME,
    EMPTY_VALUE,
    NO_QR_FOUND,
    UNREADABLE_IMAGE,
    SAVE_FAILED,
}

data class AddQrUiState(
    val name: String = "",
    val source: InputSource = InputSource.IMAGE,
    val textValue: String = "",
    val extractedImageValue: String = "",
    val isDecoding: Boolean = false,
    val isSaving: Boolean = false,
    val error: AddQrError? = null,
    val saved: Boolean = false,
) {
    val activeValue: String
        get() = when (source) {
            InputSource.TEXT -> textValue
            InputSource.IMAGE -> extractedImageValue
        }

    val canSave: Boolean
        get() = name.trim().isNotEmpty() && activeValue.isNotBlank() && !isDecoding && !isSaving
}

class AddQrViewModel(
    private val repository: QrCodeRepository,
    private val imageDecoder: QrCodeImageDecoder,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AddQrUiState())
    val uiState: StateFlow<AddQrUiState> = _uiState.asStateFlow()

    fun onNameChange(name: String) {
        _uiState.update { state ->
            state.copy(
                name = name,
                error = if (state.error == AddQrError.EMPTY_NAME) null else state.error,
            )
        }
    }

    fun onSourceChange(source: InputSource) {
        _uiState.update { it.copy(source = source, error = null) }
    }

    fun onTextValueChange(value: String) {
        _uiState.update { state ->
            state.copy(
                textValue = value,
                error = if (state.error == AddQrError.EMPTY_VALUE) null else state.error,
            )
        }
    }

    fun onExtractedImageValueChange(value: String) {
        _uiState.update { state ->
            state.copy(
                extractedImageValue = value,
                error = if (state.error == AddQrError.EMPTY_VALUE) null else state.error,
            )
        }
    }

    fun onImageSelected(uriString: String) {
        if (_uiState.value.isDecoding) return
        _uiState.update { it.copy(isDecoding = true, error = null) }
        viewModelScope.launch {
            when (val result = imageDecoder.decode(uriString)) {
                is DecodeResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isDecoding = false,
                            extractedImageValue = result.value,
                            error = null,
                        )
                    }
                }
                DecodeResult.NoQrCodeFound -> {
                    _uiState.update {
                        it.copy(
                            isDecoding = false,
                            extractedImageValue = "",
                            error = AddQrError.NO_QR_FOUND,
                        )
                    }
                }
                DecodeResult.UnreadableImage -> {
                    _uiState.update {
                        it.copy(
                            isDecoding = false,
                            extractedImageValue = "",
                            error = AddQrError.UNREADABLE_IMAGE,
                        )
                    }
                }
            }
        }
    }

    fun save() {
        val current = _uiState.value
        if (current.isDecoding || current.isSaving) return

        val trimmedName = current.name.trim()
        val value = current.activeValue
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(error = AddQrError.EMPTY_NAME) }
            return
        }
        if (value.isBlank()) {
            _uiState.update { it.copy(error = AddQrError.EMPTY_VALUE) }
            return
        }

        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            try {
                repository.add(name = trimmedName, value = value)
                _uiState.update { it.copy(isSaving = false, saved = true) }
            } catch (_: Throwable) {
                _uiState.update { it.copy(isSaving = false, error = AddQrError.SAVE_FAILED) }
            }
        }
    }

    companion object {
        fun factory(
            repository: QrCodeRepository,
            imageDecoder: QrCodeImageDecoder,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AddQrViewModel(repository, imageDecoder) as T
            }
        }
    }
}
