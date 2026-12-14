package com.example.appscrum.data.remote.dto.auth

import com.google.gson.annotations.SerializedName

data class ProfileImageResponse(
    @SerializedName("message")
    val message: String,

    @SerializedName("image_url")
    val imageUrl: String
)