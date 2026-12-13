package com.example.appscrum.presentation.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.appscrum.data.remote.dto.auth.UserProfileUpdateRequest

@Composable
fun EditProfileScreen(viewModel: AuthViewModel, onUpdateSuccess: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    val profile = uiState.profile

    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }

    LaunchedEffect(profile) {
        profile?.let {
            fullName = it.fullName
            phone = it.phone.orEmpty()
            bio = it.bio.orEmpty()
        }
    }

    LaunchedEffect(uiState.profileUpdateSuccessful) {
        if (uiState.profileUpdateSuccessful) {
            onUpdateSuccess()
            viewModel.clearMessages()
        }
    }

    Column(modifier = Modifier.padding(16.dp)) {
        Text("Editar perfil")

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text("Nombre completo") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Teléfono") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = bio,
            onValueChange = { bio = it },
            label = { Text("Biografía") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                viewModel.updateProfile(
                    UserProfileUpdateRequest(
                        fullName = fullName,
                        phone = phone.ifBlank { null },
                        bio = bio.ifBlank { null }
                    )
                )
            },
            enabled = !uiState.isLoading,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (uiState.isLoading) { "Guardando..." } else { "Guardar cambios" }) }
        uiState.errorMessage?.let { Text(it) }
    }
}