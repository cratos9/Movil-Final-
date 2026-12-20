package com.example.appscrum.data.remote.api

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
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.Streaming
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST

interface AuthApi {

    @POST("api/v1/auth/register")
    suspend fun register(@Body request: UserRegisterRequest): LoginUserDto

    @POST("api/v1/auth/login")
    suspend fun login(@Body request: UserLoginRequest): LoginResponse

    @GET("api/v1/auth/profile")
    suspend fun getProfile(@Header("Authorization") authorization: String): UserProfileDto

    @PATCH("api/v1/auth/update")
    suspend fun updateProfile(@Header("Authorization") authorization: String, @Body request: UserProfileUpdateRequest): UserProfileDto

    @POST("api/v1/auth/refresh")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): RefreshTokenResponse

    @DELETE("api/v1/auth/account")
    suspend fun deactivateAccount(@Header("Authorization") authorization: String): Response<Unit>

    @Streaming
    @GET("api/v1/auth/profile/image")
    suspend fun getProfilePicture(@Header("Authorization") authorization: String): ResponseBody

    @Multipart
    @POST("api/v1/auth/profile/image")
    suspend fun uploadProfilePicture(@Header("Authorization") authorization: String, @Part file: MultipartBody.Part): ProfileImageResponse

    @DELETE("api/v1/auth/profile/image")
    suspend fun deleteProfilePicture(@Header("Authorization") authorization: String): Response<Unit>

    @POST("api/v1/auth/logout")
    suspend fun logout(@Header("Authorization") authorization: String): Response<Unit>

    @PATCH("api/v1/auth/change-password")
    suspend fun changePassword(@Header("Authorization") authorization: String, @Body request: ChangePasswordRequest): Response<Unit>

    @POST("api/v1/auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): ForgotPasswordResponse
}