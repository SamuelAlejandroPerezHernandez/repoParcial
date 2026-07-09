package com.example.rankeuca2.model

data class Option(
    val id: Int = 0,
    val name: String,
    val imageUrl: String,
    val votes: Int = 0,
    val questionId: Int = 0,
)