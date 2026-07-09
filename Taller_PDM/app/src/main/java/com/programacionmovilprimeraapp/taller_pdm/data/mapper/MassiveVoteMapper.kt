package com.programacionmovilprimeraapp.taller_pdm.data.mapper

import com.programacionmovilprimeraapp.taller_pdm.data.dto.QuestionDto
import com.programacionmovilprimeraapp.taller_pdm.data.entities.OptionEntity
import com.programacionmovilprimeraapp.taller_pdm.data.entities.QuestionEntity

fun QuestionDto.toEntity(): QuestionEntity {
    return QuestionEntity(
        id = id,
        title = text
    )
}

fun List<QuestionDto>.toEntities(): Pair<List<QuestionEntity>, List<OptionEntity>> {
    val questions = this.map { it.toEntity() }
    val options = this.flatMap { qDto ->
        qDto.options.map { oDto ->
            OptionEntity(
                id = oDto.id,
                name = oDto.value,
                imageUrl = "",
                questionId = qDto.id,
                votes = oDto.votes
            )
        }
    }
    return Pair(questions, options)
}
