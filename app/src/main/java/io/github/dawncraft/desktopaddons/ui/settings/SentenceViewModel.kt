package io.github.dawncraft.desktopaddons.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.dawncraft.desktopaddons.api.SentenceApi
import io.github.dawncraft.desktopaddons.data.Sentence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SentenceUiState(
    val sentences: List<Sentence> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isEnd: Boolean = false,
    val loadFailed: Boolean = false,
    val isSubmitting: Boolean = false,
)

class SentenceViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(SentenceUiState())
    val uiState: StateFlow<SentenceUiState> = _uiState.asStateFlow()

    init {
        loadMore()
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, loadFailed = false) }
            val fetched = SentenceApi.getSentences(0, PAGE_SIZE)
            if (fetched == null) {
                _uiState.update { it.copy(isRefreshing = false, loadFailed = true) }
            } else {
                _uiState.update {
                    it.copy(
                        sentences = fetched,
                        isRefreshing = false,
                        isLoading = false,
                        isEnd = fetched.size < PAGE_SIZE,
                        loadFailed = false,
                    )
                }
            }
        }
    }

    fun loadMore() {
        val current = _uiState.value
        if (current.isLoading || current.isEnd) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadFailed = false) }
            val fetched = SentenceApi.getSentences(current.sentences.size, PAGE_SIZE)
            if (fetched == null) {
                _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            } else {
                _uiState.update {
                    it.copy(
                        sentences = it.sentences + fetched,
                        isLoading = false,
                        isEnd = fetched.size < PAGE_SIZE,
                        loadFailed = false,
                    )
                }
            }
        }
    }

    fun addSentence(
        sentence: String,
        author: String,
        from: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val (success, msg) = SentenceApi.addSentence(sentence, author, from)
            _uiState.update { it.copy(isSubmitting = false) }
            if (success) {
                _uiState.value = SentenceUiState()
                loadMore()
            }
            onResult(success, msg)
        }
    }

    companion object {
        private const val PAGE_SIZE = 20
    }
}
