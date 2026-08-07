package com.example.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.Vacancy
import com.example.viewmodel.OcrState
import com.example.viewmodel.VacancyViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddVacancyScreen(
    viewModel: VacancyViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    
    val ocrState by viewModel.ocrState.collectAsState()

    // Form states
    var jobTitle by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var salary by remember { mutableStateOf("") }
    var publicationDate by remember { mutableStateOf("") }

    // Update form when OCR succeeds
    LaunchedEffect(ocrState) {
        if (ocrState is OcrState.Success) {
            val vacancy = (ocrState as OcrState.Success).vacancy
            jobTitle = vacancy.jobTitle
            companyName = vacancy.companyName
            location = vacancy.location
            salary = vacancy.salary
            publicationDate = vacancy.publicationDate
        }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        selectedImageUri = uri
        uri?.let {
            if (Build.VERSION.SDK_INT < 28) {
                @Suppress("DEPRECATION")
                val decodedBitmap = MediaStore.Images.Media.getBitmap(context.contentResolver, it)
                bitmap = decodedBitmap
            } else {
                val source = ImageDecoder.createSource(context.contentResolver, it)
                bitmap = ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                }
            }
            viewModel.resetOcrState()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Añadir Vacante") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Imagen seleccionada",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Ninguna imagen seleccionada")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(onClick = { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text(if (bitmap == null) "Seleccionar Imagen" else "Cambiar Imagen")
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (bitmap != null && ocrState is OcrState.Idle) {
                Button(onClick = { viewModel.analyzeImage(bitmap!!) }) {
                    Text("Extraer Datos (OCR)")
                }
            }

            when (ocrState) {
                is OcrState.Loading -> {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Analizando imagen...")
                }
                is OcrState.Error -> {
                    Text("Error: ${(ocrState as OcrState.Error).message}", color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { viewModel.analyzeImage(bitmap!!) }) {
                        Text("Reintentar")
                    }
                }
                is OcrState.Success -> {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Revisa y edita los datos extraídos:", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    OutlinedTextField(
                        value = jobTitle,
                        onValueChange = { jobTitle = it },
                        label = { Text("Título del puesto") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it },
                        label = { Text("Empresa") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Ubicación") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = salary,
                        onValueChange = { salary = it },
                        label = { Text("Salario") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = publicationDate,
                        onValueChange = { publicationDate = it },
                        label = { Text("Fecha de publicación") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = {
                            val newVacancy = Vacancy(
                                jobTitle = jobTitle,
                                companyName = companyName,
                                location = location,
                                salary = salary,
                                publicationDate = publicationDate
                            )
                            viewModel.saveVacancy(newVacancy)
                            onSaved()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Guardar Vacante")
                    }
                }
                else -> {}
            }
        }
    }
}
