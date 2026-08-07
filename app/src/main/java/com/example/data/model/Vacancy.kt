package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vacancies")
data class Vacancy(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val jobTitle: String,
    val companyName: String,
    val location: String,
    val salary: String,
    val publicationDate: String,
    val status: String = "Activa"
)
