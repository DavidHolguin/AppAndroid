package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.Vacancy
import kotlinx.coroutines.flow.Flow

@Dao
interface VacancyDao {
    @Query("SELECT * FROM vacancies ORDER BY id DESC")
    fun getAllVacancies(): Flow<List<Vacancy>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVacancy(vacancy: Vacancy)

    @Update
    suspend fun updateVacancy(vacancy: Vacancy)

    @Delete
    suspend fun deleteVacancy(vacancy: Vacancy)
}
