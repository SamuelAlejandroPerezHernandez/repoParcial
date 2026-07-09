package com.example.rankeuca2.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.rankeuca2.model.Option

@Entity(
    tableName   = "options",
    foreignKeys = [
        ForeignKey(
            entity        = QuestionEntity::class,
            parentColumns = ["id"],
            childColumns  = ["questionId"],
            onDelete      = ForeignKey.CASCADE
        )
    ],
    indices = [Index("questionId")]
)
data class OptionEntity(
    @PrimaryKey
    val id: Int,
    val name: String,
    val imageUrl: String,
    val votes: Int = 0,
    val questionId: Int,
)

fun OptionEntity.toModel(): Option {
    return Option(
        id         = id,
        name       = name,
        imageUrl   = imageUrl,
        votes      = votes,
        questionId = questionId,
    )
}

fun Option.toEntity(): OptionEntity {
    return OptionEntity(
        id         = id,
        name       = name,
        imageUrl   = imageUrl,
        votes      = votes,
        questionId = questionId,
    )
}