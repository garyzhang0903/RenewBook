package com.renewbook.app

import android.app.Application
import com.renewbook.app.reminder.ReminderCenter
import com.renewbook.app.reminder.ReminderScheduler

class RenewBookApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ReminderCenter.ensureChannel(this)
        ReminderScheduler.ensureScheduled(this)
    }
}
