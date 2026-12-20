package com.renewbook.app.reminder

import android.Manifest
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
import com.renewbook.app.MainActivity
import com.renewbook.app.R
import com.renewbook.app.model.Subscription
import com.renewbook.app.util.formatMoney
import java.time.LocalDate

/**
 * 只用系统通知提醒：不申请精确闹钟权限、不注册开机广播。
 * 每天由 WorkManager 跑一次，扫到「快到期的 / 已经过期的」就发通知。
 */
object ReminderCenter {

    const val CHANNEL_ID = "renewal_due"
    private const val TEST_NOTIFICATION_ID = 2048

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_desc)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun notifyDue(context: Context, sub: Subscription) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        val today = LocalDate.now()
        val days = sub.daysUntil(today)
        val body = when {
            days < 0 -> "已经过期 ${-days} 天，记得处理或标记已续费"
            days == 0L -> "今天到期 · ${formatMoney(sub.amountCents)} / ${sub.cycleLabel}"
            else -> "还有 $days 天到期 · ${formatMoney(sub.amountCents)} / ${sub.cycleLabel}"
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_SUB_ID, sub.id)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            sub.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${sub.name} 要续费了")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(sub.id.hashCode(), notification)
        } catch (_: SecurityException) {
            // 用户关掉了通知权限
        }
    }

    /**
     * 设置页的「发送测试通知」：立即弹一条，用来确认通知权限和渠道都正常。
     * 没授权时返回 false，由界面引导用户去开。
     */
    fun sendTestNotification(context: Context): Boolean {
        if (!canPostNotifications(context)) return false
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            TEST_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("测试通知")
            .setContentText("提醒能正常送达。到期前一天、当天和过期时都会用这种方式提醒你。")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("提醒能正常送达。到期前一天、当天和过期时都会用这种方式提醒你。")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    /** 标记续费 / 删除之后，把那条提醒撤掉 */
    fun cancelNotification(context: Context, subscriptionId: String) {
        NotificationManagerCompat.from(context).cancel(subscriptionId.hashCode())
    }
}
