package io.github.dawncraft.desktopaddons.ui.widget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.dawncraft.desktopaddons.api.SentenceApi
import io.github.dawncraft.desktopaddons.data.Sentence
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WidgetUiState(
    val source: Sentence.Source = Sentence.Source.Hitokoto,
    val sid: String = "",
    val sentence: Sentence? = null,
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
)

class WidgetViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(WidgetUiState())
    val uiState: StateFlow<WidgetUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null

    init {
        refreshSentence()
    }

    fun selectSource(source: Sentence.Source) {
        if (_uiState.value.source == source) return
        _uiState.update { it.copy(source = source, sid = "", sentence = null) }
        refreshSentence()
    }

    fun updateSid(sid: String) {
        _uiState.update { it.copy(sid = sid) }
    }

    fun refreshSentence() {
        val current = _uiState.value
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadFailed = false) }
            val result = SentenceApi.getSentence(current.source, current.sid)
            _uiState.update {
                it.copy(
                    sentence = result ?: it.sentence,
                    isLoading = false,
                    loadFailed = result == null,
                )
            }
        }
    }
}
