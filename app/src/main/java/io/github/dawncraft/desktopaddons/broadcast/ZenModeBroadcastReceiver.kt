package io.github.dawncraft.desktopaddons.broadcast

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.dawncraft.desktopaddons.R

class ZenModeBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_USER_PRESENT) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            return
        }
        val isZenMode = isZenMode(context)
        when (action) {
            ACTION_SWITCH -> {
                setZenMode(context, !isZenMode)
                sendNotification(context, !isZenMode)
            }
            Intent.ACTION_SCREEN_OFF -> sendNotification(context, isZenMode)
        }
    }

    companion object {
        const val ACTION_SWITCH = "desktopaddons.intent.action.SWITCH_ZEN_MODE"
        const val CHANNEL_ID = "ZEN_MODE"
        const val NOTIFICATION_ID = 233

        private var instance: ZenModeBroadcastReceiver? = null

        fun isZenModeGranted(context: Context): Boolean {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            return manager.isNotificationPolicyAccessGranted
        }

        private fun isZenMode(context: Context): Boolean {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            return manager.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        }

        private fun setZenMode(context: Context, enabled: Boolean) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val mode = if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
            else NotificationManager.INTERRUPTION_FILTER_ALL
            manager.setInterruptionFilter(mode)
        }

        @SuppressLint("MissingPermission")
        private fun sendNotification(context: Context, checked: Boolean) {
            val layout = RemoteViews(context.packageName, R.layout.notification_zen_mode)
            layout.setImageViewResource(R.id.imageButtonZen, R.drawable.ic_zen_mode)
            if (checked) {
                layout.setTextViewText(R.id.textViewZen, context.getString(R.string.zen_mode_open))
                layout.setInt(
                    R.id.imageButtonZen,
                    "setColorFilter",
                    ContextCompat.getColor(context, R.color.primary),
                )
            }
            val intent = Intent(context, ZenModeBroadcastReceiver::class.java).apply {
                action = ACTION_SWITCH
            }
            val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            layout.setOnClickPendingIntent(R.id.imageButtonZen, pendingIntent)

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setShowWhen(false)
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomContentView(layout)
                .setSound(null)
                .setVibrate(null)
                .setLights(0, 0, 0)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }

        fun register(context: Context) {
            if (instance != null) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.zen_mode_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.zen_mode_channel_desc)
                    setSound(null, null)
                    vibrationPattern = null
                    enableLights(false)
                    setShowBadge(false)
                    setBypassDnd(true)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                NotificationManagerCompat.from(context).createNotificationChannel(channel)
            }
            val receiver = ZenModeBroadcastReceiver()
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            ContextCompat.registerReceiver(
                context.applicationContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            instance = receiver
        }

        fun unregister(context: Context) {
            val receiver = instance ?: return
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            runCatching { context.applicationContext.unregisterReceiver(receiver) }
            instance = null
        }
    }
}
