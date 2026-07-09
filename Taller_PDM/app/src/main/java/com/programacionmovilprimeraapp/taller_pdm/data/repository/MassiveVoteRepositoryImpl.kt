package com.programacionmovilprimeraapp.taller_pdm.data.repository

import com.programacionmovilprimeraapp.taller_pdm.data.database.dao.OptionDao
import com.programacionmovilprimeraapp.taller_pdm.data.database.dao.QuestionDao
import com.programacionmovilprimeraapp.taller_pdm.data.dto.QuestionDto
import com.programacionmovilprimeraapp.taller_pdm.data.dto.VoteItem
import com.programacionmovilprimeraapp.taller_pdm.data.dto.VoteRequest
import com.programacionmovilprimeraapp.taller_pdm.data.dto.VoteResponse
import com.programacionmovilprimeraapp.taller_pdm.data.entities.toModel
import com.programacionmovilprimeraapp.taller_pdm.data.mapper.toEntities
import com.programacionmovilprimeraapp.taller_pdm.data.model.Option
import com.programacionmovilprimeraapp.taller_pdm.data.model.Question
import com.programacionmovilprimeraapp.taller_pdm.data.remote.KtorClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MassiveVoteRepositoryImpl(
    private val questionDao: QuestionDao,
    private val optionDao: OptionDao
) : MassiveVoteRepository {

    override fun getQuestionsWithChoices(): Flow<Map<Question, List<Option>>> {
        return questionDao.getQuestionsWithOptions().map { list ->
            list.associate { qwo ->
                qwo.question.toModel() to qwo.options.map { it.toModel() }
            }
        }
    }

    override suspend fun syncQuestions() {
        try {
            val response: List<QuestionDto> = KtorClient.client.get("parcialtres/questions").body()
            
            val (questions, options) = response.toEntities()

            questionDao.deleteAllQuestions()
            questionDao.insertQuestions(questions)
            optionDao.insertOptions(options)
        } catch (e: Exception) {
            throw e
        }
    }

    override suspend fun submitVotes(votes: List<Pair<Int, Int>>) {
        try {
            val request = VoteRequest(votes = votes.map { VoteItem(it.first, it.second) })
            val response: VoteResponse = KtorClient.client.post("parcialtres/votes") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body()

            optionDao.clearUserChoices()
            for (vote in votes) {
                optionDao.setUserChoice(vote.second)
            }
            
            for (updated in response.updated) {
                optionDao.updateVotes(updated.id, updated.votes)
            }
        } catch (e: Exception) {
            throw e
        }
    }
}
