package com.programacionmovilprimeraapp.taller_pdm.data.model

data class Option(
    val id: Int = 0,
    val name: String,
    val imageUrl: String = "",
    val questionId: Int = 0,
    val votes: Int = 0,
    val isUserChoice: Boolean = false
)
