package com.example.appscrum.data.repository

import com.example.appscrum.core.network.RetrofitClient
import com.example.appscrum.data.local.session.SessionManager
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.HttpException

internal class Conexion(private val sesion: SessionManager, private val repositorio: AuthRepository) {
    suspend fun pedir(ruta: String, metodo: String = "GET", datos: JSONObject = JSONObject()): String {
        val token = sesion.getAccessToken() ?: error("Inicia sesión para continuar.")
        val api = RetrofitClient.equipo
        val destino = "api/v1/$ruta"
        val cuerpo = datos.toString().toRequestBody("application/json".toMediaType())
        return try {
            repositorio.executeWithRefresh(token) { actual ->
                val cabecera = "Bearer $actual"
                val respuesta = when (metodo) {
                    "GET" -> api.consultar(destino, cabecera)
                    "POST" -> api.crear(destino, cabecera, cuerpo)
                    "PATCH" -> api.editar(destino, cabecera, cuerpo)
                    "DELETE" -> api.retirar(destino, cabecera, cuerpo)
                    else -> error("Método no admitido")
                }
                respuesta.use { it.string() }
            }
        } catch (errorHttp: HttpException) {
            val detalle = runCatching {
                JSONObject(errorHttp.response()?.errorBody()?.string().orEmpty()).opt("detail") as? String
            }.getOrNull()
            error(detalle ?: "No se pudo completar la operación (${errorHttp.code()}).")
        }
    }

    suspend fun lista(ruta: String): List<JSONObject> {
        val arreglo = JSONArray(pedir(ruta))
        return List(arreglo.length()) { arreglo.getJSONObject(it) }
    }
}
