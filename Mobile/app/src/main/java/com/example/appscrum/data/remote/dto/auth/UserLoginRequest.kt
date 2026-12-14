package com.example.appscrum.data.remote.dto.auth

import com.google.gson.annotations.SerializedName

data class UserLoginRequest(
    @SerializedName("email")
    val email: String,

    @SerializedName("password")
    val password: String
)