package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.api.*
import com.example.data.db.AppDatabase
import com.example.data.model.Vacancy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

sealed class OcrState {
    object Idle : OcrState()
    object Loading : OcrState()
    data class Success(val vacancy: Vacancy) : OcrState()
    data class Error(val message: String) : OcrState()
}

class VacancyViewModel(application: Application) : AndroidViewModel(application) {

    private val vacancyDao = AppDatabase.getDatabase(application).vacancyDao()

    val vacancies: StateFlow<List<Vacancy>> = vacancyDao.getAllVacancies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _ocrState = kotlinx.coroutines.flow.MutableStateFlow<OcrState>(OcrState.Idle)
    val ocrState: StateFlow<OcrState> = _ocrState

    fun resetOcrState() {
        _ocrState.value = OcrState.Idle
    }

    fun saveVacancy(vacancy: Vacancy) {
        viewModelScope.launch(Dispatchers.IO) {
            vacancyDao.insertVacancy(vacancy)
        }
    }
    
    fun deleteVacancy(vacancy: Vacancy) {
        viewModelScope.launch(Dispatchers.IO) {
            vacancyDao.deleteVacancy(vacancy)
        }
    }

    private fun Bitmap.toBase64(): String {
        val outputStream = ByteArrayOutputStream()
        // Resize image to avoid payload too large. 
        // A maximum dimension of 1024 should be enough for OCR.
        val maxDimension = 1024f
        val scale = Math.min(maxDimension / width, maxDimension / height)
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(this, (width * scale).toInt(), (height * scale).toInt(), true)
        } else {
            this
        }
        resized.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }

    fun analyzeImage(bitmap: Bitmap) {
        _ocrState.value = OcrState.Loading
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val apiKey = BuildConfig.GEMINI_API_KEY
                if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
                    _ocrState.value = OcrState.Error("Gemini API Key is missing.")
                    return@launch
                }

                val prompt = "Extrae los datos de esta vacante de empleo. Responde solo con un JSON con los siguientes campos: jobTitle, companyName, location, salary, publicationDate. Si algún campo no se encuentra, usa el valor 'No especificado'. Para la fecha usa el formato YYYY-MM-DD o 'No especificada'."
                
                val schema = buildJsonObject {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("jobTitle") { put("type", "STRING") }
                        putJsonObject("companyName") { put("type", "STRING") }
                        putJsonObject("location") { put("type", "STRING") }
                        putJsonObject("salary") { put("type", "STRING") }
                        putJsonObject("publicationDate") { put("type", "STRING") }
                    }
                }

                val requestBody = GenerateContentRequest(
                    contents = listOf(
                        Content(
                            parts = listOf(
                                Part(text = prompt),
                                Part(inlineData = InlineData(mimeType = "image/jpeg", data = bitmap.toBase64()))
                            )
                        )
                    ),
                    generationConfig = GenerationConfig(
                        responseFormat = ResponseFormat(
                            type = "application/json",
                            schema = schema
                        ),
                        temperature = 0.1f
                    )
                )

                val response = RetrofitClient.service.generateContent(apiKey, requestBody)
                val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                
                if (jsonText != null) {
                    try {
                        val jsonObject = Json.parseToJsonElement(jsonText).jsonObject
                        val extracted = Vacancy(
                            jobTitle = jsonObject["jobTitle"]?.jsonPrimitive?.content ?: "No especificado",
                            companyName = jsonObject["companyName"]?.jsonPrimitive?.content ?: "No especificado",
                            location = jsonObject["location"]?.jsonPrimitive?.content ?: "No especificado",
                            salary = jsonObject["salary"]?.jsonPrimitive?.content ?: "No especificado",
                            publicationDate = jsonObject["publicationDate"]?.jsonPrimitive?.content ?: "No especificada"
                        )
                        withContext(Dispatchers.Main) {
                            _ocrState.value = OcrState.Success(extracted)
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            _ocrState.value = OcrState.Error("Error parsing JSON: ${e.message}")
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        _ocrState.value = OcrState.Error("No response from Gemini")
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _ocrState.value = OcrState.Error("Network error: ${e.message}")
                }
            }
        }
    }
}
