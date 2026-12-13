package com.example.appscrum.data.remote.api

import com.example.appscrum.data.remote.dto.auth.LoginResponse
import com.example.appscrum.data.remote.dto.auth.LoginUserDto
import com.example.appscrum.data.remote.dto.auth.RefreshTokenRequest
import com.example.appscrum.data.remote.dto.auth.RefreshTokenResponse
import com.example.appscrum.data.remote.dto.auth.UserLoginRequest
import com.example.appscrum.data.remote.dto.auth.UserProfileDto
import com.example.appscrum.data.remote.dto.auth.UserProfileUpdateRequest
import com.example.appscrum.data.remote.dto.auth.UserRegisterRequest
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
}