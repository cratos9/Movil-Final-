package com.example.appscrum.data.remote.dto.team

import com.google.gson.annotations.SerializedName

internal data class TareaDto(
    val id: String, val title: String, val status: String,
    val project: String, val sprint: String?, val minutes: Int
)

internal data class EntradaDto(
    val id: String,
    @SerializedName("ticket_id") val ticketId: String,
    @SerializedName("started_at") val inicio: String,
    @SerializedName("ended_at") val fin: String?,
    @SerializedName("elapsed_seconds") val segundos: Int?,
    @SerializedName("reported_minutes") val minutos: Int,
    val description: String?
)

internal data class ProyectoDto(val id: String, val name: String)

internal data class SprintDto(
    val name: String, val status: String, val goal: String?,
    @SerializedName("start_date") val inicio: String,
    @SerializedName("end_date") val fin: String,
    @SerializedName("ticket_titles") val titulos: List<String>?
)

internal data class AvisoDto(
    val id: String, val title: String, val message: String,
    @SerializedName("created_at") val fecha: String,
    @SerializedName("read_at") val lectura: String?
)

internal data class PreferenciasDto(
    @SerializedName("push_critical_bug") val criticos: Boolean,
    @SerializedName("push_code_review") val revisiones: Boolean
)

internal data class RegistroTiempo(@SerializedName("reported_minutes") val minutos: Int)
internal data class Dispositivo(val token: String)

internal data class CambioPreferencia(
    @SerializedName("push_critical_bug") val criticos: Boolean? = null,
    @SerializedName("push_code_review") val revisiones: Boolean? = null
)

internal data class RevisorDto(
    val id: String,
    @SerializedName("full_name") val nombre: String
)
