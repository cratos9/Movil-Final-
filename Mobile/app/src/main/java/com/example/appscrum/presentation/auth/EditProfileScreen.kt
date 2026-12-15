package com.example.appscrum.presentation.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.appscrum.core.designsystem.theme.workflowAccent
import com.example.appscrum.data.remote.dto.auth.UserProfileUpdateRequest

@Composable
fun EditProfileScreen(viewModel: AuthViewModel, onUpdateSuccess: () -> Unit, onChangePasswordClick: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    val profile = uiState.profile
    val accent = MaterialTheme.workflowAccent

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

    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Editar perfil", style = MaterialTheme.typography.headlineMedium, color = accent.primary)

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text("Nombre completo") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.primary,
                focusedLabelColor = accent.primary,
                cursorColor = accent.secondary
            )
        )

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Teléfono") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.primary,
                focusedLabelColor = accent.primary,
                cursorColor = accent.secondary
            )
        )

        OutlinedTextField(
            value = bio,
            onValueChange = { bio = it },
            label = { Text("Biografía") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 5,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.primary,
                focusedLabelColor = accent.primary,
                cursorColor = accent.secondary
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                viewModel.updateProfile(
                    UserProfileUpdateRequest(
                        fullName = fullName.trim(),
                        phone = phone.ifBlank { null },
                        bio = bio.ifBlank { null }
                    )
                )
            },
            enabled = !uiState.isLoading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = Color.White)
        ) {
            Text(
                text = if (uiState.isLoading) {
                    "Guardando..."
                } else {
                    "Guardar cambios"
                }
            )
        }

        Button(
            onClick = onChangePasswordClick,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = accent.secondary, contentColor = Color.White)
        ) { Text("Cambiar contraseña") }
        uiState.errorMessage?.let { Text(text = it, color = MaterialTheme.colorScheme.error) }
    }
}