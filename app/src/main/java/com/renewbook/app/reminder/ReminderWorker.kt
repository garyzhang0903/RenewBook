package com.renewbook.app.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.renewbook.app.data.BookRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * 每天跑一次：把「进入提醒窗口」和「已经过期」的订阅推成通知。
 * - 单独关掉通知、或「只记录」的订阅直接跳过
 * - 距到期天数 <= 提前提醒天数：提醒
 * - 已过期：默认只在过期第一天提醒一次；开了「到期重复提醒」就每天提醒
 */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        ReminderCenter.ensureChannel(context)
        val data = BookRepository(context).data.first()
        val today = LocalDate.now()

        data.subscriptions.filter { it.needsReminder() }.forEach { sub ->
            val days = sub.daysUntil(today)
            val shouldNotify = when {
                days > sub.remindDaysBefore -> false
                days >= 0 -> true
                else -> sub.repeatReminder || days == -1L
            }
            if (shouldNotify) {
                ReminderCenter.notifyDue(context, sub)
            }
        }
        return Result.success()
    }
}
