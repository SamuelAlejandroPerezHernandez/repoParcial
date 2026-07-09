package com.programacionmovilprimeraapp.taller_pdm.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

sealed class Routes: NavKey {
    
    @Serializable
    data object QuestionsScreen : Routes()

    @Serializable
    data class OptionsScreen(val questionId: Int) : Routes()

    @Serializable
    data object MassiveVoteScreen : Routes()

    @Serializable
    data object ResultsScreen : Routes()
}
