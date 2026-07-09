package com.programacionmovilprimeraapp.taller_pdm.data.repository

import com.programacionmovilprimeraapp.taller_pdm.data.model.Option
import kotlinx.coroutines.flow.Flow

interface OptionRepository {
    fun getOptions(questionId: Int): Flow<List<Option>>
    suspend fun addOption(name: String, imageUrl: String, questionId: Int)
    suspend fun deleteOption(option: Option)
}