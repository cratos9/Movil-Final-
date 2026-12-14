package com.example.appscrum.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.appscrum.MainActivity
import com.example.appscrum.data.local.session.SessionManager
import com.example.appscrum.data.repository.EquipoRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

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
        val sesionActiva = runCatching {
            runBlocking {
                withTimeoutOrNull(2000L) {
                    SessionManager(applicationContext).hasSession()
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
