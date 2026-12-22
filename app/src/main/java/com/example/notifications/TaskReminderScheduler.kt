package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.TaskEntity
import com.example.util.DateUtils

object TaskReminderScheduler {
    const val CHANNEL_ID = "jejak_task_reminders"
    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

    private const val OFFSET_24H = 24L * 60L * 60L * 1000L
    private const val OFFSET_1H = 60L * 60L * 1000L
    private const val OFFSET_15M = 15L * 60L * 1000L

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pengingat Tenggat Tugas",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Notifikasi saat tugas mendekati waktu pengumpulan."
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleForTask(
        context: Context,
        task: TaskEntity,
        memberCount: Int,
        enabled: Boolean = true,
    ) {
        cancelForTask(context, task.id)
        if (!enabled || task.isCompleted) return
        val deadline = task.deadlineEpochMillis ?: return

        ensureChannel(context)
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val now = System.currentTimeMillis()
        val typeTag = if (task.isGroup) {
            if (memberCount > 0) "Kelompok ($memberCount anggota)" else "Kelompok"
        } else {
            "Individu"
        }
        val deadlineLabel = DateUtils.fullDateTimeLabel(deadline, task.hasDeadlineTime)

        val slots = buildList {
            add(Triple(1, deadline - OFFSET_24H, "Tenggat besok · $deadlineLabel ($typeTag)"))
            add(Triple(2, deadline - OFFSET_1H, "Tinggal 1 jam lagi · $deadlineLabel ($typeTag)"))
            if (task.hasDeadlineTime) {
                add(Triple(3, deadline - OFFSET_15M, "15 menit menuju pengumpulan · $typeTag"))
            }
        }

        slots.forEach { (slot, triggerAt, bodyText) ->
            if (triggerAt > now + 5_000L) {
                val requestCode = requestCodeFor(task.id, slot)
                val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                    putExtra(EXTRA_TASK_ID, task.id)
                    putExtra(EXTRA_NOTIFICATION_ID, requestCode)
                    putExtra(EXTRA_TITLE, "Tenggat mendekat: ${task.title}")
                    putExtra(EXTRA_BODY, bodyText)
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                runCatching {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                }
            }
        }
    }

    fun cancelForTask(context: Context, taskId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        (1..3).forEach { slot ->
            val requestCode = requestCodeFor(taskId, slot)
            val intent = Intent(context, TaskReminderReceiver::class.java)
            val existing = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (existing != null) {
                alarmManager.cancel(existing)
                existing.cancel()
            }
        }
    }

    fun sendTestNotification(context: Context): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            999001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Pengingat Jejak aktif")
            .setContentText("Notifikasi tugas akan muncul 24 jam, 1 jam, dan 15 menit sebelum tenggat.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        return runCatching {
            NotificationManagerCompat.from(context).notify(999001, notification)
            true
        }.getOrDefault(false)
    }

    private fun requestCodeFor(taskId: Long, slot: Int): Int {
        return ((taskId.toInt() and 0x0FFFFFFF) * 10) + slot
    }
}
