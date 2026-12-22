package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.JejakDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val tasks = JejakDatabase.getInstance(context).jejakDao().getUpcomingIncompleteTasks()
                tasks.forEach { item ->
                    TaskReminderScheduler.scheduleForTask(
                        context = context,
                        task = item.task,
                        memberCount = item.members.size,
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}
