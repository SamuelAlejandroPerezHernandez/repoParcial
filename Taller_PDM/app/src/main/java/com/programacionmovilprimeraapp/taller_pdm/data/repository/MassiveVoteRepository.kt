package com.programacionmovilprimeraapp.taller_pdm.data.repository

import com.programacionmovilprimeraapp.taller_pdm.data.model.Option
import com.programacionmovilprimeraapp.taller_pdm.data.model.Question
import kotlinx.coroutines.flow.Flow

interface MassiveVoteRepository {
    fun getQuestionsWithChoices(): Flow<Map<Question, List<Option>>>
    suspend fun syncQuestions()
    suspend fun submitVotes(votes: List<Pair<Int, Int>>)
}
