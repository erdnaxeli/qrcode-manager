package io.github.erdnaxeli.qrcodemanager.ui.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.erdnaxeli.qrcodemanager.data.QrCodeEntity
import io.github.erdnaxeli.qrcodemanager.data.QrCodeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

data class CollectionUiState(
    val allItems: List<QrCodeEntity> = emptyList(),
    val visibleItems: List<QrCodeEntity> = emptyList(),
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isLoading: Boolean = true,
) {
    val isEmptyCollection: Boolean get() = !isLoading && allItems.isEmpty()
    val hasNoSearchMatches: Boolean
        get() = !isLoading && allItems.isNotEmpty() && searchQuery.isNotBlank() && visibleItems.isEmpty()
}

class CollectionViewModel(
    private val repository: QrCodeRepository,
) : ViewModel() {
    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)

    val uiState: StateFlow<CollectionUiState> = combine(
        repository.observeAll(),
        searchQuery,
        isSearchActive,
    ) { items, query, searchActive ->
        val normalizedQuery = normalizeForSearch(query.trim())
        val filtered = if (normalizedQuery.isEmpty()) {
            items
        } else {
            items.filter { normalizeForSearch(it.name).contains(normalizedQuery) }
        }
        CollectionUiState(
            allItems = items,
            visibleItems = filtered,
            searchQuery = query,
            isSearchActive = searchActive,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CollectionUiState(),
    )

    fun setSearchActive(active: Boolean) {
        isSearchActive.value = active
        if (!active) {
            searchQuery.value = ""
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun rename(id: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.rename(id, trimmed)
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            repository.delete(id)
        }
    }

    companion object {
        private val COMBINING_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")

        internal fun normalizeForSearch(input: String): String {
            val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
            return COMBINING_MARKS.replace(decomposed, "").lowercase(Locale.ROOT)
        }

        fun factory(repository: QrCodeRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CollectionViewModel(repository) as T
                }
            }
    }
}
