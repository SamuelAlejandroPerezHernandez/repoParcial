package com.programacionmovilprimeraapp.taller_pdm.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay

import com.programacionmovilprimeraapp.taller_pdm.screens.OptionsScreen
import com.programacionmovilprimeraapp.taller_pdm.screens.QuestionsScreen
import com.programacionmovilprimeraapp.taller_pdm.screens.MassiveVoteScreen
import com.programacionmovilprimeraapp.taller_pdm.screens.ResultsScreen

@Composable
fun NavigationWrapper(){
    val backStack = rememberNavBackStack(Routes.QuestionsScreen)

    NavDisplay(
        backStack = backStack,

        onBack = {
            backStack.removeLastOrNull()
        },

        entryProvider = entryProvider{
            entry<Routes.OptionsScreen>{
                OptionsScreen(
                    questionId = it.questionId
                )
            }

            entry<Routes.QuestionsScreen>{
                QuestionsScreen(
                    onQuestionClick = {
                            questionId -> backStack.add(Routes.OptionsScreen(questionId))
                    },
                    onMassiveVoteClick = {
                        backStack.add(Routes.MassiveVoteScreen)
                    },
                    onResultsClick = {
                        backStack.add(Routes.ResultsScreen)
                    }
                )
            }

            entry<Routes.MassiveVoteScreen>{
                MassiveVoteScreen(
                    onBack = { backStack.removeLastOrNull() },
                    onVoteSuccess = { backStack.add(Routes.ResultsScreen) }
                )
            }

            entry<Routes.ResultsScreen>{
                ResultsScreen(
                    onNewVote = { backStack.add(Routes.MassiveVoteScreen) }
                )
            }
        }
    )
}
