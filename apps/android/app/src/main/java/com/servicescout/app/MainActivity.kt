package com.servicescout.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.ui.theme.ServiceScoutTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import retrofit2.Retrofit
import retrofit2.http.GET
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import javax.inject.Inject

// --- End-to-end Health Check Setup ---

@Serializable
data class HealthResponse(
    val status: String,
    val db: String,
    val error: String? = null
)

interface ApiService {
    @GET("health")
    suspend fun getHealth(): HealthResponse
}

@HiltViewModel
class MainViewModel @Inject constructor() : ViewModel() {
    private val _healthStatus = MutableStateFlow("Checking backend status...")
    val healthStatus: StateFlow<String> = _healthStatus.asStateFlow()

    init {
        checkHealth()
    }

    private fun checkHealth() {
        viewModelScope.launch {
            try {
                // Using 10.0.2.2 which is the special alias to your host loopback interface in Android emulator
                val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }
                val client = OkHttpClient.Builder().addInterceptor(logging).build()
                val contentType = "application/json".toMediaType()
                val json = Json { ignoreUnknownKeys = true }
                
                val retrofit = Retrofit.Builder()
                    .baseUrl("http://10.0.2.2:4000/")
                    .client(client)
                    .addConverterFactory(json.asConverterFactory(contentType))
                    .build()

                val api = retrofit.create(ApiService::class.java)
                val response = api.getHealth()
                _healthStatus.value = "Backend OK: ${response.status} (DB: ${response.db})"
            } catch (e: Exception) {
                _healthStatus.value = "Backend Error: ${e.message}"
            }
        }
    }
}

// --- Main Activity ---

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ServiceScoutTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val viewModel: MainViewModel by viewModels()
                    val status by viewModel.healthStatus.collectAsState()
                    
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(text = status)
                    }
                }
            }
        }
    }
}
