package com.programacionmovilprimeraapp.taller_pdm.data

import android.content.Context
import com.programacionmovilprimeraapp.taller_pdm.data.database.AppDatabase
import com.programacionmovilprimeraapp.taller_pdm.data.repository.OptionRepository
import com.programacionmovilprimeraapp.taller_pdm.data.repository.OptionRepositoryImpl
import com.programacionmovilprimeraapp.taller_pdm.data.repository.QuestionRepository
import com.programacionmovilprimeraapp.taller_pdm.data.repository.QuestionRepositoryImpl
import com.programacionmovilprimeraapp.taller_pdm.data.repository.MassiveVoteRepository
import com.programacionmovilprimeraapp.taller_pdm.data.repository.MassiveVoteRepositoryImpl

class AppProvider(context: Context) {

    private val appDatabase = AppDatabase.getDatabase(context)

    private val questionDao = appDatabase.questionDao()
    private val optionDao = appDatabase.optionDao()

    private val questionRepository: QuestionRepository =
        QuestionRepositoryImpl(questionDao)

    private val optionRepository: OptionRepository =
        OptionRepositoryImpl(optionDao)

    private val massiveVoteRepository: MassiveVoteRepository =
        MassiveVoteRepositoryImpl(questionDao, optionDao)

    fun provideQuestionRepository(): QuestionRepository {
        return questionRepository
    }

    fun provideOptionRepository(): OptionRepository {
        return optionRepository
    }

    fun provideMassiveVoteRepository(): MassiveVoteRepository {
        return massiveVoteRepository
    }
}
