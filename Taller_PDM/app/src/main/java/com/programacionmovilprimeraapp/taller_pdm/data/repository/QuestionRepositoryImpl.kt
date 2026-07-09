package com.programacionmovilprimeraapp.taller_pdm.data.repository

import com.programacionmovilprimeraapp.taller_pdm.data.database.dao.QuestionDao
import com.programacionmovilprimeraapp.taller_pdm.data.entities.QuestionEntity
import com.programacionmovilprimeraapp.taller_pdm.data.entities.toModel
import com.programacionmovilprimeraapp.taller_pdm.data.model.Question
import com.programacionmovilprimeraapp.taller_pdm.data.model.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class QuestionRepositoryImpl(
    private val questionDao: QuestionDao
) : QuestionRepository {

    override fun getQuestions(): Flow<List<Question>> {
        return questionDao.getQuestionsWithOptions().map { list ->
            list.map { it.toModel() }
        }
    }

    override suspend fun addQuestion(title: String) {
        questionDao.insertQuestion(QuestionEntity(title = title))
    }

    override suspend fun deleteQuestion(question: Question) {
        questionDao.deleteQuestion(question.toEntity())
    }
}