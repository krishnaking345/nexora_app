package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.security.MessageDigest

object NexoraNotificationHelper {
    const val EXTRA_OPEN_APP_UPDATE = "nexora_open_app_update"
    const val FCM_DATA_TYPE_KEY = "type"
    const val FCM_DATA_TYPE_APP_UPDATE = "app_update"
    private const val UPDATE_NOTIFICATION_ID = 4102

    fun channelId(context: Context): String =
        context.getString(R.string.update_notification_channel_id)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            channelId(context),
            context.getString(R.string.update_notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.update_notification_channel_desc)
            enableVibration(true)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasRuntimeNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun areNotificationsEnabled(context: Context): Boolean {
        return hasRuntimeNotificationPermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun showAppUpdateNotification(
        context: Context,
        title: String,
        body: String
    ) {
        if (!hasRuntimeNotificationPermission(context)) return
        ensureChannels(context)

        // Never attach untrusted URLs to the PendingIntent; MainActivity reads the active release from Firestore.
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_APP_UPDATE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            UPDATE_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val safeTitle = title.trim().ifBlank { "NEXORA update available" }.take(100)
        val safeBody = body.trim()
            .ifBlank { "Tap to inspect release notes and download the latest official APK." }
            .take(240)

        val notification = NotificationCompat.Builder(context, channelId(context))
            .setSmallIcon(R.drawable.ic_stat_nexora)
            .setColor(ContextCompat.getColor(context, R.color.nexora_soft_blue))
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently; safely skip posting.
        }
    }

    fun shouldOpenAppUpdate(intent: Intent?): Boolean {
        if (intent == null) return false
        return intent.getBooleanExtra(EXTRA_OPEN_APP_UPDATE, false) ||
            intent.getStringExtra(FCM_DATA_TYPE_KEY) == FCM_DATA_TYPE_APP_UPDATE
    }

    fun clearOpenAppUpdateExtras(intent: Intent?) {
        intent?.removeExtra(EXTRA_OPEN_APP_UPDATE)
        intent?.removeExtra(FCM_DATA_TYPE_KEY)
    }

    /**
     * Produces a deterministic 64-char lowercase hex SHA-256 document ID for an FCM token
     * so raw registration tokens never appear in Firestore document paths or logs.
     */
    fun hashToken(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (byte in digest) {
            sb.append(String.format("%02x", byte))
        }
        return sb.toString()
    }
}
