package com.example.appscrum.data.remote.api

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Url

internal interface EquipoApi {
    @GET
    suspend fun consultar(@Url ruta: String, @Header("Authorization") sesion: String): ResponseBody

    @POST
    suspend fun crear(@Url ruta: String, @Header("Authorization") sesion: String, @Body datos: RequestBody): ResponseBody

    @PATCH
    suspend fun editar(@Url ruta: String, @Header("Authorization") sesion: String, @Body datos: RequestBody): ResponseBody

    @HTTP(method = "DELETE", hasBody = true)
    suspend fun retirar(@Url ruta: String, @Header("Authorization") sesion: String, @Body datos: RequestBody): ResponseBody
}
