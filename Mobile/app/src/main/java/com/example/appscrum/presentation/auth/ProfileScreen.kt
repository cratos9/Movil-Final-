package com.example.appscrum.presentation.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.appscrum.core.designsystem.theme.workflowAccent
import java.io.File

@Composable
fun ProfileScreen(viewModel: AuthViewModel, onEditProfile: () -> Unit, onAccountDeactivated: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()
    val profile = uiState.profile
    val accent = MaterialTheme.workflowAccent

    var showDeactivateConfirmation by remember { mutableStateOf(false) }
    var showImageDeleteConfirmation by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(contract = ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.uploadProfilePicture(it) }
    }

    LaunchedEffect(Unit) {
        viewModel.getProfile()
        viewModel.getProfilePicture()
    }

    LaunchedEffect(uiState.isAccountDeactivated) {
        if (uiState.isAccountDeactivated) {
            onAccountDeactivated()
        }
    }

    Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = "Mi perfil", style = MaterialTheme.typography.headlineMedium, color = accent.primary)

        Spacer(modifier = Modifier.height(8.dp))

        if (uiState.isProfileImageLoading) {
            CircularProgressIndicator(modifier = Modifier.size(120.dp), color = accent.primary)
        } else if (uiState.profileImagePath != null) {
            AsyncImage(
                model = File(uiState.profileImagePath!!),
                contentDescription = "Imagen de perfil",
                modifier = Modifier.size(120.dp).clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(text = "No se pudo cargar la imagen de perfil.", color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = !uiState.isProfileImageUploading && !uiState.isProfileImageDeleting && !uiState.isProfileImageLoading,
            colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = Color.White)
        ) { Text("Cambiar imagen") }

        if (uiState.isProfileImageUploading) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = accent.secondary)
            Text(text = "Subiendo imagen...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (profile?.profilePicture != null && profile.profilePicture != "default.png") {
            OutlinedButton(
                onClick = { showImageDeleteConfirmation = true },
                enabled = !uiState.isProfileImageUploading && !uiState.isProfileImageDeleting && !uiState.isProfileImageLoading
            ) { Text(text = "Restaurar imagen predeterminada", color = accent.secondary) }
        }

        if (uiState.isProfileImageDeleting) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = accent.secondary)
            Text(text = "Restaurando imagen...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (uiState.isLoading && profile == null) {
            CircularProgressIndicator(color = accent.primary)
            Text("Cargando perfil...")
        }

        if (profile != null) {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfileDataItem("Nombre", profile.fullName)
                    ProfileDataItem("Usuario", profile.username)
                    ProfileDataItem("Correo", profile.email)
                    ProfileDataItem("Teléfono", profile.phone ?: "No registrado")
                    ProfileDataItem("Biografía", profile.bio ?: "Sin biografía")
                    ProfileDataItem("Verificado", if (profile.isVerified) "Sí" else "No")
                    ProfileDataItem("Fecha de creación", profile.createdAt)
                }
            }

            Button(
                onClick = onEditProfile,
                enabled = !uiState.isLoading,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = Color.White)
            ) { Text("Editar perfil") }

            OutlinedButton(
                onClick = { showDeactivateConfirmation = true },
                enabled = !uiState.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) { Text(text = "Desactivar cuenta", color = MaterialTheme.colorScheme.error) }
        }

        uiState.errorMessage?.let { Text(text = it, color = MaterialTheme.colorScheme.error) }
        uiState.successMessage?.let { Text(text = it, color = accent.secondary) }
    }

    if (showImageDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showImageDeleteConfirmation = false },
            title = { Text("Restaurar imagen") },
            text = { Text("¿Deseas eliminar tu imagen personalizada y volver a utilizar la imagen predeterminada?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showImageDeleteConfirmation = false
                        viewModel.deleteProfilePicture()
                    }
                ) { Text(text = "Confirmar", color = accent.primary) }
            },
            dismissButton = { TextButton(onClick = { showImageDeleteConfirmation = false }) { Text("Cancelar") } }
        )
    }

    if (showDeactivateConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeactivateConfirmation = false },
            title = { Text("Desactivar cuenta") },
            text = { Text("¿Estás seguro de que deseas desactivar tu cuenta?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeactivateConfirmation = false
                        viewModel.deactivateAccount()
                    }
                ) { Text(text = "Confirmar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeactivateConfirmation = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun ProfileDataItem(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
    }
}