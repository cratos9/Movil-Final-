package com.example.appscrum.data.repository

import com.example.appscrum.data.local.session.SessionManager
import com.example.appscrum.core.network.RetrofitClient
import com.example.appscrum.data.remote.api.AuthApi
import com.example.appscrum.data.remote.dto.auth.LoginResponse
import com.example.appscrum.data.remote.dto.auth.LoginUserDto
import com.example.appscrum.data.remote.dto.auth.RefreshTokenRequest
import com.example.appscrum.data.remote.dto.auth.RefreshTokenResponse
import com.example.appscrum.data.remote.dto.auth.UserLoginRequest
import com.example.appscrum.data.remote.dto.auth.UserProfileDto
import com.example.appscrum.data.remote.dto.auth.UserProfileUpdateRequest
import com.example.appscrum.data.remote.dto.auth.UserRegisterRequest
import com.example.appscrum.data.remote.dto.auth.ProfileImageResponse
import com.example.appscrum.data.remote.dto.auth.ChangePasswordRequest
import com.example.appscrum.data.remote.dto.auth.ForgotPasswordRequest
import com.example.appscrum.data.remote.dto.auth.ForgotPasswordResponse
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import retrofit2.Response

class AuthRepository(private val sessionManager: SessionManager, private val authApi: AuthApi = RetrofitClient.authApi) {

    private val refreshMutex = Mutex()

    suspend fun register(request: UserRegisterRequest): LoginUserDto { return authApi.register(request) }
    suspend fun login(request: UserLoginRequest): LoginResponse { return authApi.login(request) }
    suspend fun getProfile(accessToken: String): UserProfileDto { return executeWithRefresh(accessToken) { authApi.getProfile("Bearer $it") } }
    suspend fun updateProfile(accessToken: String, request: UserProfileUpdateRequest): UserProfileDto {
        return executeWithRefresh(accessToken) { authApi.updateProfile("Bearer $it", request) }
    }
    suspend fun deactivateAccount(accessToken: String): Response<Unit> {
        return executeWithRefresh(accessToken) {
            val response = authApi.deactivateAccount("Bearer $it")
            if (response.code() == 401) { throw HttpException(response) }
            response
        }
    }

    suspend fun getProfilePicture(accessToken: String): ResponseBody {
        return executeWithRefresh(accessToken) { authApi.getProfilePicture("Bearer $it") }
    }

    suspend fun uploadProfilePicture(accessToken: String, file: MultipartBody.Part): ProfileImageResponse {
        return executeWithRefresh(accessToken) { authApi.uploadProfilePicture("Bearer $it", file) }
    }

    suspend fun deleteProfilePicture(accessToken: String): Response<Unit> {
        return executeWithRefresh(accessToken) {
            val response = authApi.deleteProfilePicture("Bearer $it")
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            response
        }
    }

    suspend fun refreshToken(refreshToken: String): RefreshTokenResponse {
        return authApi.refreshToken(RefreshTokenRequest(refreshToken))
    }

    suspend fun logout(accessToken: String) {
        val response = authApi.logout("Bearer $accessToken")

        if (!response.isSuccessful) {
            throw HttpException(response)
        }
    }

    suspend fun changePassword(accessToken: String, request: ChangePasswordRequest) {
        val response = authApi.changePassword(authorization = "Bearer $accessToken", request = request)

        if (!response.isSuccessful) {
            throw HttpException(response)
        }
    }

    suspend fun forgotPassword(request: ForgotPasswordRequest): ForgotPasswordResponse {
        return authApi.forgotPassword(request)
    }

    internal suspend fun <T> executeWithRefresh(accessToken: String, request: suspend (String) -> T): T {

        try {
            return request(accessToken)

        } catch (exception: HttpException) {

            if (exception.code() != 401) {
                throw exception
            }
        }

        val newAccessToken = refreshMutex.withLock {
            val currentAccessToken = sessionManager.getAccessToken()

            if (!currentAccessToken.isNullOrBlank() && currentAccessToken != accessToken) {
                currentAccessToken
            } else {

                val currentRefreshToken = sessionManager.getRefreshToken()
                if (currentRefreshToken.isNullOrBlank()) {
                    sessionManager.clearSession()
                    throw IllegalStateException("No existe un refresh token válido.")
                }

                try {
                    val response = refreshToken(currentRefreshToken)
                    sessionManager.saveSession(accessToken = response.accessToken, refreshToken = response.refreshToken)
                    response.accessToken

                } catch (exception: HttpException) {
                    if (exception.code() == 401 || exception.code() == 403) {
                        sessionManager.clearSession()
                    }

                    throw exception
                }
            }
        }

        return request(newAccessToken)
    }
}