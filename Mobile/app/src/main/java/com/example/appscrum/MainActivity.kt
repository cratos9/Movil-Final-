package com.example.appscrum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appscrum.core.designsystem.theme.WorkflowTheme
import com.example.appscrum.data.preferences.UserPreferencesDataStore
import com.example.appscrum.data.preferences.ThemePreferencesRepository
import com.example.appscrum.presentation.navigation.AuthNavigation
import com.example.appscrum.presentation.theme.ThemeViewModel
import com.example.appscrum.presentation.theme.ThemeViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dataStore = remember { UserPreferencesDataStore(applicationContext) }
            val repository = remember(dataStore) { ThemePreferencesRepository(dataStore) }
            val factory = remember(repository) { ThemeViewModelFactory(repository) }
            val themeViewModel: ThemeViewModel = viewModel(factory = factory)
            val preferences by themeViewModel.uiState.collectAsState()

            WorkflowTheme(themeMode = preferences.themeMode, accentColor = preferences.accentColor) {

                Surface(modifier = Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                    AuthNavigation(themeViewModel = themeViewModel)
                }
            }
        }
    }
}