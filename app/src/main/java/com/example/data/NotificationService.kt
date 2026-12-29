package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Native Android System Notification Engine for CAMPUSYNC.
 * Posts heads-up OS notifications for JIU room status changes with deep-link routing
 * directly into Classroom Finder, and fails gracefully when permission is denied or blocked.
 */
class CampusNotificationService(private val context: Context) {

    init {
        ensureNotificationChannel()
    }

    private fun ensureNotificationChannel() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "JIU Classroom Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Real-time availability alerts for Union Building 201–205 & Main Building 211."
                    enableVibration(true)
                }
                val manager = context.getSystemService(NotificationManager::class.java)
                manager?.createNotificationChannel(channel)
            }
        } catch (_: Exception) {
            // Safe no-op if system service unavailable
        }
    }

    fun hasSystemPermission(): Boolean {
        return try {
            val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            if (!notificationsEnabled) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun getPermissionStatus(
        userEnabledPref: Boolean,
        hasRequestedBefore: Boolean
    ): NotificationPermissionStatus {
        val osAllowed = hasSystemPermission()
        return when {
            userEnabledPref && osAllowed -> NotificationPermissionStatus.ACTIVE
            !osAllowed && hasRequestedBefore -> NotificationPermissionStatus.BLOCKED
            !osAllowed && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> NotificationPermissionStatus.BLOCKED
            else -> NotificationPermissionStatus.OFF
        }
    }

    /**
     * Posts a high-priority native system notification.
     * Returns true if delivered to the OS notification shade, or false if fallback toast/banner should be shown.
     */
    fun sendNotification(
        title: String,
        body: String,
        roomId: String? = null,
        notificationId: Int = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
    ): Boolean {
        if (!hasSystemPermission()) return false
        return try {
            ensureNotificationChannel()
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_SCREEN, SCREEN_CLASSROOM_FINDER)
                if (roomId != null) putExtra(EXTRA_ROOM_ID, roomId)
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                pendingFlags
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_campusync)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun openAppNotificationSettings() {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.fromParts("package", context.packageName, null)
                }
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            // Safe fallback if Settings cannot be opened
        }
    }

    companion object {
        const val CHANNEL_ID = "campusync_room_alerts"
        const val EXTRA_OPEN_SCREEN = "campusync_extra_open_screen"
        const val EXTRA_ROOM_ID = "campusync_extra_room_id"
        const val SCREEN_CLASSROOM_FINDER = "CLASSROOM_FINDER"
    }
}
