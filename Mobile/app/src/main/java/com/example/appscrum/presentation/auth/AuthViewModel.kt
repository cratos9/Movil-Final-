package com.example.appscrum.presentation.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.appscrum.data.local.session.SessionManager
import com.example.appscrum.data.remote.dto.auth.LoginUserDto
import com.example.appscrum.data.remote.dto.auth.UserLoginRequest
import com.example.appscrum.data.remote.dto.auth.UserRegisterRequest
import com.example.appscrum.data.remote.dto.auth.UserProfileDto
import com.example.appscrum.data.remote.dto.auth.UserProfileUpdateRequest
import com.example.appscrum.data.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class AuthUiState(
    val isLoading: Boolean = false,
    val user: LoginUserDto? = null,
    val profile: UserProfileDto? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isAuthenticated: Boolean = false,
    val profileUpdateSuccessful: Boolean = false,
    val isAccountDeactivated: Boolean = false
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager(application)
    private val repository = AuthRepository(sessionManager)
    internal val equipo = com.example.appscrum.data.repository.EquipoRepository(sessionManager, repository)
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init { restoreSession() }

    private fun restoreSession() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                val accessToken = sessionManager.getAccessToken()
                val refreshToken = sessionManager.getRefreshToken()

                if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) {
                    _uiState.value = AuthUiState()
                    return@launch
                }

                val profile = repository.getProfile(accessToken)
                val newAccessToken = sessionManager.getAccessToken()
                val newRefreshToken = sessionManager.getRefreshToken()

                _uiState.value = AuthUiState(
                    isLoading = false,
                    profile = profile,
                    accessToken = newAccessToken,
                    refreshToken = newRefreshToken,
                    isAuthenticated = true
                )

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: HttpException) {

                if (exception.code() == 401 || exception.code() == 403) {
                    sessionManager.clearSession()
                    _uiState.value = AuthUiState(errorMessage = "Tu sesión expiró. Inicia sesión nuevamente.")
                } else {
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = getErrorMessage(exception))
                }

            } catch (exception: IOException) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = "No se pudo comprobar la sesión. Comprueba tu conexión.")
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = getErrorMessage(exception))
            }
        }
    }

    fun login(email: String, password: String) {

        if (email.isBlank() || password.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Completa todos los campos.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)

            try {
                val response = repository.login(UserLoginRequest(email = email.trim(), password = password))
                sessionManager.saveSession(accessToken = response.accessToken, refreshToken = response.refreshToken)
                _uiState.value = AuthUiState(
                    user = response.user,
                    accessToken = response.accessToken,
                    refreshToken = response.refreshToken,
                    isAuthenticated = true,
                    successMessage = "Inicio de sesión exitoso."
                )

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = getErrorMessage(exception))
            }
        }
    }

    fun register(username: String, email: String, password: String, confirmPassword: String, fullName: String) {

        if (username.isBlank() || email.isBlank() || password.isBlank() || confirmPassword.isBlank() || fullName.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Completa todos los campos.")
            return
        }

        if (password != confirmPassword) {
            _uiState.value = _uiState.value.copy(errorMessage = "Las contraseñas no coinciden.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)

            try {
                repository.register(UserRegisterRequest(username = username.trim(), email = email.trim(), password = password, confirmPassword = confirmPassword, fullName = fullName.trim()))
                _uiState.value = AuthUiState(successMessage = "Cuenta creada correctamente. Inicia sesión.")

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = getErrorMessage(exception))
            }
        }
    }

    fun getProfile() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

            try {
                val accessToken = sessionManager.getAccessToken() ?: throw IllegalStateException("No existe una sesión activa.")
                val profile = repository.getProfile(accessToken)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    profile = profile,
                    accessToken = sessionManager.getAccessToken(),
                    refreshToken = sessionManager.getRefreshToken(),
                    isAuthenticated = true
                )

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = getErrorMessage(exception))
            }
        }
    }

    fun updateProfile(request: UserProfileUpdateRequest) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null, profileUpdateSuccessful = false)

            try {
                val accessToken = sessionManager.getAccessToken() ?: throw IllegalStateException("No existe una sesión activa.")
                val updatedProfile = repository.updateProfile(accessToken = accessToken, request = request)

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    profile = updatedProfile,
                    accessToken = sessionManager.getAccessToken(),
                    refreshToken = sessionManager.getRefreshToken(),
                    profileUpdateSuccessful = true,
                    successMessage = "Perfil actualizado correctamente."
                )

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = getErrorMessage(exception))
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            try {
                sessionManager.clearSession()
                _uiState.value = AuthUiState(successMessage = "Sesión cerrada correctamente.")

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "No se pudo cerrar la sesión localmente.")
            }
        }
    }

    fun deactivateAccount() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

            try {
                val accessToken = sessionManager.getAccessToken() ?: throw IllegalStateException("No existe una sesión activa.")
                val response = repository.deactivateAccount(accessToken)

                if (response.isSuccessful) {
                    sessionManager.clearSession()
                    _uiState.value = AuthUiState(successMessage = "Cuenta desactivada correctamente.", isAccountDeactivated = true)
                } else {
                    throw HttpException(response)
                }

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = getErrorMessage(exception))
            }
        }
    }

    fun refreshSession() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

            try {
                val currentRefreshToken = sessionManager.getRefreshToken() ?: throw IllegalStateException("No existe un refresh token.")
                val response = repository.refreshToken(currentRefreshToken)
                sessionManager.saveSession(accessToken = response.accessToken, refreshToken = response.refreshToken)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    accessToken = response.accessToken,
                    refreshToken = response.refreshToken,
                    isAuthenticated = true,
                    successMessage = "Sesión renovada correctamente."
                )

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: HttpException) {

                if (exception.code() == 401 || exception.code() == 403) {
                    sessionManager.clearSession()
                    _uiState.value = AuthUiState(errorMessage = "Tu sesión expiró. Inicia sesión nuevamente.")
                } else {
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = getErrorMessage(exception))
                }

            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = getErrorMessage(exception))
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null, profileUpdateSuccessful = false)
    }

    private fun getErrorMessage(exception: Exception): String {
        return when (exception) {
            is HttpException -> {
                when (exception.code()) {
                    401 -> "Correo, contraseña o sesión inválidos."
                    403 -> "Tu cuenta no tiene autorización para realizar esta acción."
                    409 -> "El usuario o correo ya está registrado."
                    422 -> "Los datos proporcionados no son válidos."
                    429 -> "Demasiados intentos. Inténtalo más tarde."
                    in 500..599 -> "Error interno del servidor."
                    else -> "Ocurrió un error HTTP: ${exception.code()}."
                }
            }

            is IOException -> {
                "No se pudo conectar con el servidor. Comprueba tu conexión."
            }

            else -> {
                exception.message ?: "Ocurrió un error inesperado."
            }
        }
    }
}