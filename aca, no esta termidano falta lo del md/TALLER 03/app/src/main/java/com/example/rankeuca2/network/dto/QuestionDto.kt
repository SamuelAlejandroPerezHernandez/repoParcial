package com.example.rankeuca2.network.dto

import com.example.rankeuca2.database.entities.OptionEntity
import com.example.rankeuca2.database.entities.QuestionEntity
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
    val votes: Int
)

fun QuestionDto.toEntity(): QuestionEntity {
    return QuestionEntity(
        id    = id,
        title = text,
    )
}

fun OptionDto.toEntity(questionId: Int): OptionEntity {
    return OptionEntity(
        id         = id,
        name       = value,
        imageUrl   = "",
        votes      = votes,
        questionId = questionId,
    )
}