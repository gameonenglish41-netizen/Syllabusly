package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.db.NotificationPreferenceEntity
import com.example.data.db.SyllabuslyDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootAndTimeZoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_TIME_CHANGED
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = SyllabuslyDatabase.getInstance(context)
                val profile = db.userProfileDao().getProfileOnce() ?: return@launch
                if (!profile.onboardingComplete) return@launch
                val prefs = db.notificationPreferenceDao().getOnce() ?: NotificationPreferenceEntity()
                ReminderScheduler.rescheduleAll(context, profile, prefs)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
