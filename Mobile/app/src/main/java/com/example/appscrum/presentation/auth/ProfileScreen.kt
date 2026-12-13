package com.example.appscrum.presentation.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ProfileScreen(viewModel: AuthViewModel, onEditProfile: () -> Unit, onAccountDeactivated: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    val profile = uiState.profile
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.getProfile() }
    LaunchedEffect(uiState.isAccountDeactivated) {
        if (uiState.isAccountDeactivated) {
            onAccountDeactivated()
        }
    }

    Column(modifier = Modifier.padding(16.dp)) {
        Text("Mi perfil")

        Spacer(modifier = Modifier.height(16.dp))

        if (uiState.isLoading && profile == null) { Text("Cargando perfil...") }

        if (profile != null) {
            Text("Nombre: ${profile.fullName}")
            Text("Usuario: ${profile.username}")
            Text("Correo: ${profile.email}")
            Text("Teléfono: ${profile.phone ?: "No registrado"}")
            Text("Biografía: ${profile.bio ?: "Sin biografía"}")
            Text("Foto de perfil: ${profile.profilePicture ?: "Sin foto"}")
            Text("Verificado: ${profile.isVerified}")
            Text("Fecha de creación: ${profile.createdAt}")

            Spacer(modifier = Modifier.height(16.dp))

            Button(onClick = onEditProfile, enabled = !uiState.isLoading, modifier = Modifier.fillMaxWidth()) { Text("Editar perfil") }

            Button(
                onClick = { showDeleteConfirmation = true },
                enabled = !uiState.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Desactivar cuenta") }
        }

        uiState.errorMessage?.let { Text(it) }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Desactivar cuenta") },
            text = { Text("¿Estás seguro de que deseas desactivar tu cuenta?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        viewModel.deactivateAccount()
                    }
                ) { Text("Confirmar") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancelar") } }
        )
    }
}