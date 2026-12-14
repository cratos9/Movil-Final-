package com.example.appscrum.core.network

import com.example.appscrum.BuildConfig
import com.example.appscrum.data.remote.ApiConfig
import com.example.appscrum.data.remote.api.AuthApi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private val loggingInterceptor =
        HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

    private val okHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(loggingInterceptor)
            .build()

    private val retrofit =
        Retrofit.Builder()
            .baseUrl(if (BuildConfig.SERVIDOR_LOCAL) "http://127.0.0.1:8000/" else ApiConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    internal val equipo = retrofit.create(com.example.appscrum.data.remote.api.EquipoApi::class.java)

    val authApi: AuthApi =
        retrofit.create(AuthApi::class.java)
}