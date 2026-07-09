package com.programacionmovilprimeraapp.taller_pdm.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.programacionmovilprimeraapp.taller_pdm.data.entities.OptionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OptionDao {

    @Query("SELECT * FROM options WHERE questionId = :questionId")
    fun getOptionsForQuestion(questionId: Int): Flow<List<OptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOption(option: OptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOptions(options: List<OptionEntity>)

    @Delete
    suspend fun deleteOption(option: OptionEntity)

    @Query("UPDATE options SET isUserChoice = 0")
    suspend fun clearUserChoices()

    @Query("UPDATE options SET isUserChoice = 1 WHERE id = :optionId")
    suspend fun setUserChoice(optionId: Int)

    @Query("UPDATE options SET votes = :votes WHERE id = :optionId")
    suspend fun updateVotes(optionId: Int, votes: Int)
}
