package com.programacionmovilprimeraapp.taller_pdm.data.repository

import com.programacionmovilprimeraapp.taller_pdm.data.database.dao.OptionDao
import com.programacionmovilprimeraapp.taller_pdm.data.entities.toEntity
import com.programacionmovilprimeraapp.taller_pdm.data.entities.toModel
import kotlinx.coroutines.flow.Flow
import com.programacionmovilprimeraapp.taller_pdm.data.model.Option
import kotlinx.coroutines.flow.map

class OptionRepositoryImpl(
    private val optionDao: OptionDao
) : OptionRepository {

    override fun getOptions(questionId: Int): Flow<List<Option>> {
        return optionDao.getOptionsForQuestion(questionId).map { entities ->
            entities.map { it.toModel() }
        }
    }

    override suspend fun addOption(name: String, imageUrl: String, questionId: Int) {
        val option = Option(name = name, imageUrl = imageUrl, questionId = questionId)
        optionDao.insertOption(option.toEntity())
    }

    override suspend fun deleteOption(option: Option) {
        optionDao.deleteOption(option.toEntity())
    }
}