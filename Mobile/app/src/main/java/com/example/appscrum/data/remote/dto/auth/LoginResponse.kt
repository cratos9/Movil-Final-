package com.example.appscrum.data.remote.dto.auth

import com.google.gson.annotations.SerializedName

data class LoginUserDto(
    @SerializedName("id")
    val id: String,

    @SerializedName("username")
    val username: String,

    @SerializedName("email")
    val email: String,

    @SerializedName("full_name")
    val fullName: String,

    @SerializedName("profile_picture")
    val profilePicture: String?,

    @SerializedName("phone")
    val phone: String?,

    @SerializedName("bio")
    val bio: String?
)

data class LoginResponse(
    @SerializedName("user")
    val user: LoginUserDto,

    @SerializedName("access_token")
    val accessToken: String,

    @SerializedName("refresh_token")
    val refreshToken: String,

    @SerializedName("expiration")
    val expiration: Int
)