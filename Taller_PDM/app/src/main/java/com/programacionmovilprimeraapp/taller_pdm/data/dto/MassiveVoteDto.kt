package com.programacionmovilprimeraapp.taller_pdm.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class QuestionDto(
    val id: Int,
    val text: String,
    val options: List<OptionDto>
)

@Serializable
data class OptionDto(
    val id: Int,
    val value: String,
    val votes: Int,
    val questionId: Int? = null
)

@Serializable
data class VoteRequest(
    val votes: List<VoteItem>
)

@Serializable
data class VoteItem(
    val questionId: Int,
    val optionId: Int
)

@Serializable
data class VoteResponse(
    val updated: List<UpdatedOptionDto>
)

@Serializable
data class UpdatedOptionDto(
    val id: Int,
    val questionId: Int,
    val votes: Int
)
