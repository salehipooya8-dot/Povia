package com.pouya.povia

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.IBinder

class VoiceService : Service() {
    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "POVIA voice", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("POVIA فعال است")
            .setContentText("سرویس صوتی فعال شده؛ برای توقف، برنامه را باز کن.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true).build()
        startForeground(12, notification)
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY
    override fun onBind(intent: Intent?): IBinder? = null
    companion object { const val CHANNEL = "povia_voice" }
}
