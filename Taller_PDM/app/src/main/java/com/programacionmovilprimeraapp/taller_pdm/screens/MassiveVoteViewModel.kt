package com.programacionmovilprimeraapp.taller_pdm.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.programacionmovilprimeraapp.taller_pdm.RankeUcaApplication
import com.programacionmovilprimeraapp.taller_pdm.data.model.Option
import com.programacionmovilprimeraapp.taller_pdm.data.model.Question
import com.programacionmovilprimeraapp.taller_pdm.data.repository.MassiveVoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MassiveVoteUiState(
    val questions: Map<Question, List<Option>> = emptyMap(),
    val selectedOptions: Map<Int, Int> = emptyMap(), // questionId -> optionId
    val isLoading: Boolean = false,
    val error: String? = null,
    val voteSuccess: Boolean = false
)

class MassiveVoteViewModel(
    private val repository: MassiveVoteRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MassiveVoteUiState())
    val uiState: StateFlow<MassiveVoteUiState> = _uiState.asStateFlow()

    init {
        observeQuestions()
    }

    private fun observeQuestions() {
        viewModelScope.launch {
            repository.getQuestionsWithChoices().collect { questions ->
                _uiState.update { it.copy(questions = questions) }
            }
        }
    }

    fun refreshQuestions() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                repository.syncQuestions()
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Error al sincronizar: ${e.message}") }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun selectOption(questionId: Int, optionId: Int) {
        _uiState.update {
            it.copy(selectedOptions = it.selectedOptions + (questionId to optionId))
        }
    }

    fun submitVotes() {
        val selections = _uiState.value.selectedOptions
        val questionsCount = _uiState.value.questions.size
        
        if (selections.isEmpty() || selections.size < questionsCount) {
            _uiState.update { it.copy(error = "Por favor responde todas las preguntas") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val votes = selections.map { it.key to it.value }
                repository.submitVotes(votes)
                _uiState.update { it.copy(voteSuccess = true) }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Error al votar: ${e.message}") }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }
    
    fun resetVoteSuccess() {
        _uiState.update { it.copy(voteSuccess = false) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RankeUcaApplication
                MassiveVoteViewModel(app.appProvider.provideMassiveVoteRepository())
            }
        }
    }
}
