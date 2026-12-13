package com.example.appscrum.data.remote.dto.auth

import com.google.gson.annotations.SerializedName

data class UserRegisterRequest(
    @SerializedName("username")
    val username: String,

    @SerializedName("email")
    val email: String,

    @SerializedName("password")
    val password: String,

    @SerializedName("confirm_password")
    val confirmPassword: String,

    @SerializedName("full_name")
    val fullName: String
)