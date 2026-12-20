package com.renewbook.app.reminder

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * 每天 9 点左右检查一次。WorkManager 自己会在重启、升级后恢复任务，
 * 不需要再声明开机广播或精确闹钟权限。
 */
object ReminderScheduler {

    private const val WORK_NAME = "renewal-daily-check"

    /** 设置页「测试通知」用：马上跑一次检查，看看现在有没有该提醒的订阅 */
    fun runNow(context: Context) {
        val request = androidx.work.OneTimeWorkRequestBuilder<ReminderWorker>()
            .addTag(WORK_NAME)
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    fun ensureScheduled(context: Context) {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(9, 0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delayMillis = Duration.between(now, next).toMillis().coerceAtLeast(0L)

        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .addTag(WORK_NAME)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
