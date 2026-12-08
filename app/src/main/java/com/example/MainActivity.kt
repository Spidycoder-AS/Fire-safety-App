package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.local.FireSafetyDatabase
import com.example.data.remote.AuthenticatedMediaLoader
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.WorkerBackendApiClient
import com.example.data.repository.LearningRepository
import com.example.ui.FireSafetyApp
import com.example.ui.theme.FireSafetyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            )
        )

        val database = FireSafetyDatabase.getInstance(applicationContext)
        val repository = LearningRepository(
            dao = database.learningDao()
        )
        val firestoreSync = FirestoreSyncRepository(applicationContext)
        val workerBackendClient = WorkerBackendApiClient()
        AuthenticatedMediaLoader.configure(workerBackendClient, applicationContext)

        setContent {
            FireSafetyTheme {
                FireSafetyApp(
                    repository = repository,
                    firestoreSync = firestoreSync,
                    backendFunctions = workerBackendClient
                )
            }
        }
    }
}
