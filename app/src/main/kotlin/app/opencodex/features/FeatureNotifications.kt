package app.opencodex.features

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.opencodex.MainActivity
import app.opencodex.R
import app.opencodex.codex.CodexClient
import app.opencodex.codex.UiEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Turns the app-server notifications the UI already receives into Android
 * notifications. No command text, token, key or file path is included: only a
 * generic prompt to come back and decide in the approval sheet.
 */
class FeatureNotificationController(
    private val context: Context,
    private val codex: CodexClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val appContext = context.applicationContext

    fun start() {
        createChannel()
        scope.launch {
            codex.events.collect { event ->
                when (event) {
                    is UiEvent.TurnCompleted -> {
                        val body = when (event.status) {
                            "completed" -> "O turno terminou."
                            "interrupted" -> "O turno foi interrompido."
                            else -> "O turno terminou com erro. Abra o app para ver os detalhes."
                        }
                        post(NOTIFICATION_TURN, "Codex", body)
                    }

                    is UiEvent.Approval -> post(
                        NOTIFICATION_APPROVAL,
                        "Aprovação pendente",
                        "O Codex pediu permissão (${event.title}). Decida no app.",
                    )

                    else -> Unit
                }
            }
        }
    }

    fun stop() = scope.cancel()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java)
        if (manager?.getNotificationChannel(CHANNEL_ID) != null) return
        manager?.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Eventos do Codex",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Fim de turno e aprovações pendentes" },
        )
    }

    private fun post(id: Int, title: String, body: String) {
        if (!NotificationManagerCompat.from(appContext).areNotificationsEnabled()) return
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(appContext, 0, Intent(appContext, MainActivity::class.java), flags)
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(appContext).notify(id, notification) }
    }

    private companion object {
        const val CHANNEL_ID = "opencodex_events"
        const val NOTIFICATION_TURN = 1201
        const val NOTIFICATION_APPROVAL = 1202
    }
}
