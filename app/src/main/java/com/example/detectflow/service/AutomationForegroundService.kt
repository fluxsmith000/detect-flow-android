package com.example.detectflow.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.detectflow.DetectFlowApp

/**
 * Runs active automation scripts with a persistent notification containing Pause and Emergency Stop.
 * Uses START_NOT_STICKY so Android never unexpectedly restarts a script after termination.
 */
class AutomationForegroundService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                DetectFlowApp.instance.repository.emergencyStop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                DetectFlowApp.instance.repository.togglePausePlayback()
                return START_NOT_STICKY
            }
            else -> {
                ensureChannel()
                val scriptName = intent?.getStringExtra(EXTRA_SCRIPT_NAME) ?: "Detect Flow Automation"
                startForeground(NOTIFICATION_ID, buildNotification(scriptName))
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        val mgr = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Detect Flow Playback",
            NotificationManager.IMPORTANCE_LOW
        )
        mgr.createNotificationChannel(channel)
    }

    private fun buildNotification(scriptName: String): Notification {
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, AutomationForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val pauseIntent = PendingIntent.getService(
            this, 2,
            Intent(this, AutomationForegroundService::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Detect Flow Active")
            .setContentText(scriptName)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .addAction(0, "Pause/Resume", pauseIntent)
            .addAction(0, "Emergency Stop", stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "detect_flow_playback"
        const val NOTIFICATION_ID = 4041
        const val ACTION_PAUSE = "com.example.detectflow.ACTION_PAUSE"
        const val ACTION_STOP = "com.example.detectflow.ACTION_STOP"
        const val EXTRA_SCRIPT_NAME = "script_name"
    }
}
