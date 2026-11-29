package com.devcop.app.service

import android.app.Service
import android.content.Intent
import android.os.IBinder

class VpnForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Foreground service to keep VPN connection alive in background
        return START_STICKY
    }
}
