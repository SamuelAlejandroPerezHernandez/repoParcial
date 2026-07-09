package com.programacionmovilprimeraapp.taller_pdm.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.programacionmovilprimeraapp.taller_pdm.data.database.dao.OptionDao
import com.programacionmovilprimeraapp.taller_pdm.data.database.dao.QuestionDao
import com.programacionmovilprimeraapp.taller_pdm.data.entities.OptionEntity
import com.programacionmovilprimeraapp.taller_pdm.data.entities.QuestionEntity

@Database(
    entities = [QuestionEntity::class, OptionEntity::class],
    version = 3, // Incrementamos de 2 a 3 por el cambio de esquema
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun questionDao(): QuestionDao

    abstract fun optionDao(): OptionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context = context.applicationContext,
                    klass = AppDatabase::class.java,
                    name = "rankeuca_database"
                )
                    .fallbackToDestructiveMigration() // Activado para evitar fallos de migración en el parcial
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
