package com.example.appscrum.presentation.auth

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.appscrum.data.local.session.SessionManager
import com.example.appscrum.data.remote.dto.auth.LoginUserDto
import com.example.appscrum.data.remote.dto.auth.UserLoginRequest
import com.example.appscrum.data.remote.dto.auth.UserRegisterRequest
import com.example.appscrum.data.remote.dto.auth.UserProfileDto
import com.example.appscrum.data.remote.dto.auth.UserProfileUpdateRequest
import com.example.appscrum.data.remote.dto.auth.ChangePasswordRequest
import com.example.appscrum.data.remote.dto.auth.ForgotPasswordRequest
import com.example.appscrum.data.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.File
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
    val isAccountDeactivated: Boolean = false,
    val profileImagePath: String? = null,
    val isProfileImageLoading: Boolean = false,
    val isProfileImageUploading: Boolean = false,
    val isProfileImageDeleting: Boolean = false,
    val isLoggingOut: Boolean = false,
    val isChangingPassword: Boolean = false,
    val passwordChangeSuccessful: Boolean = false,
    val isForgotPasswordLoading: Boolean = false
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val sessionManager = SessionManager(application)
    private val repository = AuthRepository(sessionManager)
    internal val equipo = com.example.appscrum.data.repository.EquipoRepository(sessionManager, repository)
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()
    private val profileImageFile = File(application.cacheDir, "profile_picture.png")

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
                _uiState.value = AuthUiState(
                    isLoading = false,
                    profile = profile,
                    accessToken = sessionManager.getAccessToken(),
                    refreshToken = sessionManager.getRefreshToken(),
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
                repository.register(
                    UserRegisterRequest(
                        username = username.trim(),
                        email = email.trim(),
                        password = password,
                        confirmPassword = confirmPassword,
                        fullName = fullName.trim()
                    )
                )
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

    fun getProfilePicture() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProfileImageLoading = true, errorMessage = null)
            try {
                val accessToken = sessionManager.getAccessToken() ?: throw IllegalStateException("No existe una sesión activa.")
                downloadProfilePicture(accessToken)
                _uiState.value = _uiState.value.copy(isProfileImageLoading = false, profileImagePath = profileImageFile.absolutePath)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(isProfileImageLoading = false, errorMessage = getErrorMessage(exception))
            }
        }
    }


    private suspend fun downloadProfilePicture(accessToken: String) {

        try {
            val responseBody = repository.getProfilePicture(accessToken)
            val savedPath = withContext(Dispatchers.IO) {
                responseBody.use { body ->
                    val imageBytes = body.bytes()
                    if (imageBytes.isEmpty()) {
                        throw IOException("La imagen recibida está vacía")
                    }

                    profileImageFile.parentFile?.mkdirs()
                    profileImageFile.writeBytes(imageBytes)
                    if (!profileImageFile.exists() || profileImageFile.length() == 0L) {
                        throw IOException("No se pudo guardar la imagen")
                    }

                    profileImageFile.absolutePath
                }
            }

            _uiState.update {
                it.copy(
                    profileImagePath = savedPath,
                    isProfileImageLoading = false
                )
            }
        } catch (e: Exception) {
            throw e
        }
    }


    fun uploadProfilePicture(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProfileImageUploading = true, errorMessage = null, successMessage = null)

            try {
                val context = getApplication<Application>()
                val contentResolver = context.contentResolver

                val mimeType = contentResolver.getType(uri) ?: throw IllegalArgumentException("No se pudo identificar el formato de la imagen.")
                if (mimeType !in setOf("image/png", "image/jpeg", "image/webp")) {
                    throw IllegalArgumentException("Selecciona una imagen PNG, JPEG o WEBP.")
                }

                val imageBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("No se pudo leer la imagen seleccionada.")
                if (imageBytes.isEmpty()) {
                    throw IllegalArgumentException("La imagen seleccionada está vacía.")
                }

                if (imageBytes.size > 5 * 1024 * 1024) {
                    throw IllegalArgumentException("La imagen supera el límite permitido de 5 MB.")
                }

                val extension = when (mimeType) {
                    "image/jpeg" -> "jpg"
                    "image/webp" -> "webp"
                    else -> "png"
                }

                val requestBody = imageBytes.toRequestBody(mimeType.toMediaTypeOrNull())
                val imagePart = MultipartBody.Part.createFormData(name = "file", filename = "profile_picture.$extension", body = requestBody)
                val accessToken = sessionManager.getAccessToken() ?: throw IllegalStateException("No existe una sesión activa.")
                repository.uploadProfilePicture(accessToken = accessToken, file = imagePart)
                val updatedProfile = repository.getProfile(accessToken)
                downloadProfilePicture(accessToken)
                _uiState.value = _uiState.value.copy(
                    isProfileImageUploading = false,
                    profileImagePath = profileImageFile.absolutePath,
                    profile = updatedProfile,
                    accessToken = sessionManager.getAccessToken(),
                    refreshToken = sessionManager.getRefreshToken(),
                    successMessage = "Imagen de perfil actualizada correctamente."
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(isProfileImageUploading = false, errorMessage = getErrorMessage(exception))
            }
        }
    }

    fun deleteProfilePicture() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProfileImageDeleting = true, errorMessage = null, successMessage = null)
            try {
                val accessToken = sessionManager.getAccessToken() ?: throw IllegalStateException("No existe una sesión activa.")
                repository.deleteProfilePicture(accessToken)
                val updatedProfile = repository.getProfile(accessToken)
                downloadProfilePicture(accessToken)
                _uiState.value = _uiState.value.copy(
                    isProfileImageDeleting = false,
                    profileImagePath = profileImageFile.absolutePath,
                    profile = updatedProfile,
                    accessToken = sessionManager.getAccessToken(),
                    refreshToken = sessionManager.getRefreshToken(),
                    successMessage = "Imagen de perfil restaurada correctamente."
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(isProfileImageDeleting = false, errorMessage = getErrorMessage(exception))
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoggingOut = true, errorMessage = null, successMessage = null)
            var logoutSuccessful = false
            try {
                val accessToken = sessionManager.getAccessToken() ?: throw IllegalStateException("No existe una sesión activa.")
                repository.logout(accessToken)
                logoutSuccessful = true

            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = getErrorMessage(exception))
            } finally {
                sessionManager.clearSession()
                profileImageFile.delete()
                _uiState.value = _uiState.value.copy(
                    isLoggingOut = false,
                    isAuthenticated = false,
                    user = null,
                    profile = null,
                    accessToken = null,
                    refreshToken = null,
                    profileImagePath = null,
                    successMessage = if (logoutSuccessful) {
                        "Sesión cerrada correctamente."
                    } else {
                        null
                    }
                )
            }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isChangingPassword = true, errorMessage = null, successMessage = null, passwordChangeSuccessful = false)

            try {
                if (currentPassword.isBlank() || newPassword.isBlank() || confirmPassword.isBlank()) {
                    throw IllegalArgumentException("Todos los campos son obligatorios.")
                }

                if (newPassword.length !in 8..128) {
                    throw IllegalArgumentException("La nueva contraseña debe tener entre 8 y 128 caracteres.")
                }

                if (newPassword != confirmPassword) {
                    throw IllegalArgumentException("Las nuevas contraseñas no coinciden.")
                }

                if (currentPassword == newPassword) {
                    throw IllegalArgumentException("La nueva contraseña debe ser diferente a la actual.")
                }

                val accessToken = sessionManager.getAccessToken() ?: throw IllegalStateException("No existe una sesión activa.")

                repository.changePassword(accessToken, ChangePasswordRequest(
                        currentPassword = currentPassword,
                        newPassword = newPassword,
                        confirmPassword = confirmPassword
                    )
                )

                sessionManager.clearSession()
                profileImageFile.delete()

                _uiState.value = _uiState.value.copy(
                    isChangingPassword = false,
                    isAuthenticated = false,
                    user = null,
                    profile = null,
                    accessToken = null,
                    refreshToken = null,
                    profileImagePath = null,
                    passwordChangeSuccessful = true,
                    successMessage = "Contraseña actualizada. Inicia sesión nuevamente."
                )

            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isChangingPassword = false,
                    errorMessage = getErrorMessage(
                        exception,
                        mapOf(
                            400 to "La contraseña actual es incorrecta.",
                            422 to "Las nuevas contraseñas no cumplen con las validaciones."
                        )
                    )
                )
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
                    profileImageFile.delete()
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

    fun forgotPassword(email: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isForgotPasswordLoading = true, errorMessage = null, successMessage = null)

            try {
                if (email.isBlank()) {
                    throw IllegalArgumentException("El correo electrónico es obligatorio.")
                }

                repository.forgotPassword(ForgotPasswordRequest(email = email.trim())).let { response ->
                    _uiState.value = _uiState.value.copy(isForgotPasswordLoading = false, successMessage = response.message)
                }

            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isForgotPasswordLoading = false,
                    errorMessage = getErrorMessage(exception, mapOf(422 to "El correo electrónico no tiene un formato válido."))
                )
            }
        }
    }

    fun clearMessages() { _uiState.update { it.copy(errorMessage = null, successMessage = null, profileUpdateSuccessful = false, passwordChangeSuccessful = false) } }

    private fun getErrorMessage(exception: Exception, customMessages: Map<Int, String> = emptyMap()): String {
        return when (exception) {
            is HttpException -> {
                customMessages[exception.code()] ?: when (exception.code()) {
                    400 -> "La operación no se puede realizar con la imagen predeterminada."
                    401 -> "Correo, contraseña o sesión inválidos."
                    403 -> "Tu cuenta no tiene autorización para realizar esta acción."
                    409 -> "El usuario o correo ya está registrado."
                    413 -> "La imagen supera el tamaño o las dimensiones permitidas."
                    415 -> "El formato de imagen no está permitido."
                    422 -> "Los datos o la imagen proporcionada no son válidos."
                    429 -> "Demasiadas solicitudes. Inténtalo más tarde."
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