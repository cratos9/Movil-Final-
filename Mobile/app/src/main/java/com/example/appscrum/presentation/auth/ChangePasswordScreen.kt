package com.example.appscrum.presentation.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.appscrum.core.designsystem.theme.workflowAccent

@Composable
fun ChangePasswordScreen(
    viewModel: AuthViewModel,
    onPasswordChangeSuccess: () -> Unit
) {
    var currentPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    var currentPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var newPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }

    val uiState by viewModel.uiState.collectAsState()
    val accent = MaterialTheme.workflowAccent

    LaunchedEffect(uiState.passwordChangeSuccessful) {
        if (uiState.passwordChangeSuccessful) {
            onPasswordChangeSuccess()
            viewModel.clearMessages()
        }
    }

    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {

        Text(text = "Cambiar contraseña", style = MaterialTheme.typography.headlineMedium, color = accent.primary)

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = currentPassword,
            onValueChange = { currentPassword = it },
            label = { Text("Contraseña actual") },
            visualTransformation = if (currentPasswordVisible) { VisualTransformation.None } else { PasswordVisualTransformation() },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = { IconButton(onClick = { currentPasswordVisible = !currentPasswordVisible }) {
                    Icon(
                        imageVector = if (currentPasswordVisible) { Icons.Default.VisibilityOff } else { Icons.Default.Visibility },
                        contentDescription = if (currentPasswordVisible) { "Ocultar contraseña actual" } else { "Mostrar contraseña actual" },
                        tint = accent.tertiary
                    )
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent.primary, focusedLabelColor = accent.primary, cursorColor = accent.secondary)
        )

        OutlinedTextField(
            value = newPassword,
            onValueChange = { newPassword = it },
            label = { Text("Nueva contraseña") },
            visualTransformation = if (newPasswordVisible) { VisualTransformation.None } else { PasswordVisualTransformation() },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = { IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                    Icon(
                        imageVector = if (newPasswordVisible) { Icons.Default.VisibilityOff } else { Icons.Default.Visibility },
                        contentDescription = if (newPasswordVisible) { "Ocultar nueva contraseña" } else { "Mostrar nueva contraseña" },
                        tint = accent.tertiary
                    )
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent.primary, focusedLabelColor = accent.primary, cursorColor = accent.secondary)
        )

        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = { Text("Confirmar nueva contraseña") },
            visualTransformation = if (confirmPasswordVisible) { VisualTransformation.None } else { PasswordVisualTransformation() },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                    Icon(
                        imageVector = if (confirmPasswordVisible) { Icons.Default.VisibilityOff } else { Icons.Default.Visibility },
                        contentDescription = if (confirmPasswordVisible) { "Ocultar confirmación" } else { "Mostrar confirmación" },
                        tint = accent.tertiary
                    )
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent.primary, focusedLabelColor = accent.primary, cursorColor = accent.secondary)
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (uiState.errorMessage != null) {
            Text(text = uiState.errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        if (uiState.successMessage != null) {
            Text(text = uiState.successMessage!!, color = accent.secondary, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = { viewModel.changePassword(currentPassword = currentPassword, newPassword = newPassword, confirmPassword = confirmPassword) },
            enabled = !uiState.isChangingPassword,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = Color.White)
        ) { Text(text = if (uiState.isChangingPassword) { "Actualizando contraseña..." } else { "Cambiar contraseña" }) }
    }
}