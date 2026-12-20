package com.example.appscrum.presentation.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.appscrum.core.designsystem.theme.workflowAccent

@Composable
fun ForgotPasswordScreen(viewModel: AuthViewModel, onBackToLogin: () -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }

    val uiState by viewModel.uiState.collectAsState()
    val accent = MaterialTheme.workflowAccent

    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Recuperar contraseña", style = MaterialTheme.typography.headlineMedium, color = accent.primary)
        Text(text = "Ingresa tu correo electrónico. Si está registrado, recibirás un enlace para restablecer tu contraseña.", style = MaterialTheme.typography.bodyMedium)

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Correo electrónico") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent.primary, focusedLabelColor = accent.primary, cursorColor = accent.secondary)
        )

        if (uiState.errorMessage != null) {
            Text(text = uiState.errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        if (uiState.successMessage != null) {
            Text(text = uiState.successMessage!!, color = accent.secondary, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = { viewModel.forgotPassword(email.trim()) },
            enabled = !uiState.isForgotPasswordLoading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = Color.White)
        ) { Text(text = if (uiState.isForgotPasswordLoading) { "Enviando..." } else { "Enviar enlace de recuperación" }) }

        Spacer(modifier = Modifier.height(4.dp))

        androidx.compose.material3.TextButton(
            onClick = {
                viewModel.clearMessages()
                onBackToLogin()
            },
            enabled = !uiState.isForgotPasswordLoading
        ) { Text(text = "Volver al inicio de sesión", color = accent.secondary) }
    }
}