package com.renewbook.app.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 续费周期 */
enum class Cycle { MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY, CUSTOM }

/**
 * 一条订阅。金额一律用「分」存，避免浮点误差。
 */
data class Subscription(
    val id: String,
    val name: String,
    val amountCents: Long,
    val cycle: Cycle = Cycle.MONTHLY,
    val customDays: Int = 30,
    val nextDue: LocalDate,
    val remindDaysBefore: Int = 3,
    val autoRenew: Boolean = false,
    val repeatReminder: Boolean = false,
    /** 关掉后这一项不再发通知，但到期、过期照样在 App 里显示 */
    val notificationsEnabled: Boolean = true,
    /**
     * 只记录：不提醒、不参与「待续订 / 本月预计支出」这类进行中的统计，
     * 只作为已经过期的记录出现在过期页里（新建时直接把日期填成过去即可）。
     */
    val recordOnly: Boolean = false,
    val note: String = "",
    val createdAt: LocalDate = LocalDate.now(),
    val paidCount: Int = 0,
    val totalPaidCents: Long = 0L,
    val lastPaidOn: LocalDate? = null
) {
    val cycleLabel: String
        get() = when (cycle) {
            Cycle.MONTHLY -> "每月"
            Cycle.QUARTERLY -> "每季"
            Cycle.HALF_YEARLY -> "每半年"
            Cycle.YEARLY -> "每年"
            Cycle.CUSTOM -> "每 $customDays 天"
        }

    /** 从某个续费日往下推一个周期 */
    fun advance(date: LocalDate): LocalDate = when (cycle) {
        Cycle.MONTHLY -> date.plusMonths(1)
        Cycle.QUARTERLY -> date.plusMonths(3)
        Cycle.HALF_YEARLY -> date.plusMonths(6)
        Cycle.YEARLY -> date.plusYears(1)
        Cycle.CUSTOM -> date.plusDays(customDays.toLong())
    }

    fun daysUntil(today: LocalDate): Long = ChronoUnit.DAYS.between(today, nextDue)

    fun isOverdue(today: LocalDate): Boolean = nextDue.isBefore(today)

    /** 需要提醒 / 进行中统计的订阅（只记录的不算） */
    fun needsReminder(): Boolean = notificationsEnabled && !recordOnly
}

/** 一次已完成的续费（含过期后补续） */
data class PaymentRecord(
    val id: String,
    val subscriptionId: String,
    val name: String,
    val amountCents: Long,
    val dueDate: LocalDate,
    val paidDate: LocalDate,
    val wasOverdue: Boolean
)

/** 过期信息自动清理设置：两份天数各管各的，0 表示不清理 */
data class CleanupSettings(
    val expiredSubDays: Int = 30,
    val handledRecordDays: Int = 90
)

data class BookData(
    val subscriptions: List<Subscription> = emptyList(),
    val records: List<PaymentRecord> = emptyList()
) {
    fun find(id: String): Subscription? = subscriptions.firstOrNull { it.id == id }

    fun upcoming(today: LocalDate): List<Subscription> =
        subscriptions
            .filter { !it.recordOnly && !it.nextDue.isBefore(today) }
            .sortedBy { it.nextDue }

    /** 需要处理的过期项（只记录的历史账目不算，它们单独归到「过期记录」） */
    fun overdue(today: LocalDate): List<Subscription> =
        subscriptions
            .filter { !it.recordOnly && it.nextDue.isBefore(today) }
            .sortedBy { it.nextDue }

    fun pendingSpendThisMonth(today: LocalDate): Long = subscriptions
        .filter {
            !it.recordOnly &&
                it.nextDue.year == today.year &&
                it.nextDue.monthValue == today.monthValue
        }
        .sumOf { it.amountCents }

    fun recordOnlyItems(): List<Subscription> = subscriptions.filter { it.recordOnly }

    /** 过期的记录项：只记录、且日期已经过去（按日期新到旧） */
    fun overdueRecords(today: LocalDate): List<Subscription> =
        subscriptions
            .filter { it.recordOnly && it.nextDue.isBefore(today) }
            .sortedByDescending { it.nextDue }

    /** 只记录、但日期填在今天或以后：不属于「已过期」，单独列出来免得整条消失 */
    fun futureRecords(today: LocalDate): List<Subscription> =
        subscriptions
            .filter { it.recordOnly && !it.nextDue.isBefore(today) }
            .sortedByDescending { it.nextDue }

    /** 全部只记录条目，按日期新到旧 */
    fun allRecordItems(today: LocalDate): List<Subscription> =
        recordOnlyItems().sortedByDescending { it.nextDue }

    fun paidThisMonth(today: LocalDate): Long = records
        .filter { it.paidDate.year == today.year && it.paidDate.monthValue == today.monthValue }
        .sumOf { it.amountCents }

    fun handledOverdue(): List<PaymentRecord> = records.filter { it.wasOverdue }
}
