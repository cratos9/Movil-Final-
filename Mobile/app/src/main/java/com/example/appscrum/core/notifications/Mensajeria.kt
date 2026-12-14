package com.example.appscrum.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import androidx.core.app.NotificationCompat
import com.example.appscrum.MainActivity
import com.example.appscrum.data.local.session.SessionManager
import com.example.appscrum.data.repository.EquipoRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

class Mensajeria : FirebaseMessagingService() {
    companion object {
        @Volatile internal var sesion: EquipoRepository? = null
    }

    override fun onNewToken(token: String) {
        val api = sesion ?: return
        runCatching {
            runBlocking { api.registrar(token) }
        }
    }

    override fun onMessageReceived(mensaje: RemoteMessage) {
        val destinatario = mensaje.data["destinatario"]
            ?.takeIf { it.isNotBlank() } ?: return
        val sesionActiva = runCatching {
            runBlocking {
                withTimeoutOrNull(2000L) {
                    val gestorSesion = SessionManager(applicationContext)
                    if (!gestorSesion.hasSession()) return@withTimeoutOrNull false
                    val token = gestorSesion.getAccessToken() ?: return@withTimeoutOrNull false
                    val partes = token.split('.')
                    if (partes.size != 3) return@withTimeoutOrNull false
                    val datos = Base64.decode(partes[1], Base64.URL_SAFE or Base64.NO_WRAP)
                    JSONObject(String(datos, Charsets.UTF_8)).optString("sub") == destinatario
                } ?: false
            }
        }.getOrDefault(false)
        if (!sesionActiva) return

        val titulo = when (mensaje.data["tipo"]) {
            "critical_bug" -> "Bug crítico asignado"
            "code_review" -> "Revisión de código solicitada"
            else -> return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val gestor = getSystemService(NotificationManager::class.java) ?: return
        val canal = "avisos_de_equipo"
        if (Build.VERSION.SDK_INT >= 26) gestor.createNotificationChannel(
            NotificationChannel(canal, "Avisos del equipo", NotificationManager.IMPORTANCE_HIGH)
        )
        val abrir = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val aviso = NotificationCompat.Builder(this, canal)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(titulo)
            .setContentText("Consulta la bandeja de AppScrum").setContentIntent(abrir)
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build()
        gestor.notify(mensaje.data["aviso"].hashCode(), aviso)
    }
}
