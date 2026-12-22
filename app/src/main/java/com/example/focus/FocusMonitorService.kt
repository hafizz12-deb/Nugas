package com.example.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusMonitorService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private lateinit var focusPrefs: FocusPreferences
    private var lastBlockedLaunchTime = 0L
    private var lastForegroundPkg: String? = null

    override fun onCreate() {
        super.onCreate()
        focusPrefs = FocusPreferences(applicationContext)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                focusPrefs.stopSession()
                stopSelf()
            }
            return START_NOT_STICKY
        }

        val initialNotif = buildNotification(remainingMillis = 0L, blockedCount = 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                initialNotif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotif)
        }

        startMonitoringLoop()
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (isActive) {
                val cfg = focusPrefs.config.first()
                val now = System.currentTimeMillis()
                val remaining = cfg.endEpochMillis - now

                if (!cfg.isActive || remaining <= 0L) {
                    focusPrefs.stopSession()
                    stopSelf()
                    break
                }

                val manager = getSystemService(NotificationManager::class.java)
                manager?.notify(
                    NOTIFICATION_ID,
                    buildNotification(remaining, cfg.blockedPackages.size),
                )

                if (FocusHelper.hasUsageAccess(applicationContext) && cfg.blockedPackages.isNotEmpty()) {
                    val fgPkg = detectForegroundPackage(now)
                    if (fgPkg != null && fgPkg != packageName && fgPkg in cfg.blockedPackages) {
                        if (now - lastBlockedLaunchTime > 1_800L) {
                            lastBlockedLaunchTime = now
                            launchFocusShield(fgPkg, cfg.endEpochMillis)
                        }
                    }
                }

                delay(1_000L)
            }
        }
    }

    private fun detectForegroundPackage(nowMillis: Long): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val events = runCatching {
            usm.queryEvents(nowMillis - 6_000L, nowMillis)
        }.getOrNull() ?: return lastForegroundPkg

        val event = UsageEvents.Event()
        var latestPkg = lastForegroundPkg
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            @Suppress("DEPRECATION")
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            ) {
                latestPkg = event.packageName
            }
        }
        lastForegroundPkg = latestPkg
        return latestPkg
    }

    private fun launchFocusShield(blockedPkg: String, endEpochMillis: Long) {
        val shieldIntent = Intent(this, FocusShieldActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(FocusShieldActivity.EXTRA_BLOCKED_PACKAGE, blockedPkg)
            putExtra(FocusShieldActivity.EXTRA_END_EPOCH, endEpochMillis)
        }
        runCatching { startActivity(shieldIntent) }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Mode Fokus Belajar",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Menampilkan sisa waktu belajar selama mode fokus aktif."
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(remainingMillis: Long, blockedCount: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = Intent(this, FocusMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            NOTIFICATION_ID + 1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val totalSec = (remainingMillis.coerceAtLeast(0L) / 1000L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        val formattedTime = String.format(java.util.Locale.US, "%02d:%02d", mins, secs)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Mode Fokus Aktif · $formattedTime")
            .setContentText("$blockedCount aplikasi pengganggu dijaga agar tidak dibuka.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPending)
            .addAction(0, "Hentikan", stopPending)
            .build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "jejak_focus_mode"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.example.focus.ACTION_START"
        const val ACTION_STOP = "com.example.focus.ACTION_STOP"

        fun start(context: Context) {
            val intent = Intent(context, FocusMonitorService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FocusMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }
}
