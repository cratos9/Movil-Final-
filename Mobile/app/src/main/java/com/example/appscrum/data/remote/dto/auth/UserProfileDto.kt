package com.example.appscrum.data.remote.dto.auth

import com.google.gson.annotations.SerializedName

data class UserProfileDto(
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
    val bio: String?,

    @SerializedName("is_verified")
    val isVerified: Boolean,

    @SerializedName("created_at")
    val createdAt: String
)