package com.hm.dimmer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.View
import android.view.WindowManager

class DimService : Service() {

    private var overlay: View? = null
    private lateinit var wm: WindowManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Prefs.setEnabled(this, false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            Prefs.setEnabled(this, false)
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(1, buildNotification())
        applyDim()
        return START_STICKY
    }

    private fun applyDim() {
        // level 0..90  ->  alpha 0..~230
        val alpha = (Prefs.level(this) * 255 / 100).coerceIn(0, 240)
        val color = Color.argb(alpha, 0, 0, 0)

        if (overlay == null) {
            val v = View(this)
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            // extra size so it also covers status bar / nav bar / notch areas
            lp.width = resources.displayMetrics.widthPixels + 400
            lp.height = resources.displayMetrics.heightPixels + 400
            lp.x = 0
            lp.y = 0
            v.setBackgroundColor(color)
            wm.addView(v, lp)
            overlay = v
        } else {
            overlay!!.setBackgroundColor(color)
        }
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Screen Dimmer", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, DimService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_dim)
            .setContentTitle("স্ক্রিন ডিমার চালু আছে")
            .setContentText("ট্যাপ করে ডিমিং বদলান")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "বন্ধ করুন", stop).build())
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        overlay?.let { runCatching { wm.removeView(it) } }
        overlay = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.hm.dimmer.STOP"
        private const val CHANNEL = "dim"

        fun start(c: Context) {
            Prefs.setEnabled(c, true)
            c.startForegroundService(Intent(c, DimService::class.java))
            refreshTile(c)
        }

        fun stop(c: Context) {
            Prefs.setEnabled(c, false)
            c.stopService(Intent(c, DimService::class.java))
            refreshTile(c)
        }

        private fun refreshTile(c: Context) {
            runCatching {
                android.service.quicksettings.TileService.requestListeningState(
                    c, android.content.ComponentName(c, DimTileService::class.java)
                )
            }
        }
    }
}
