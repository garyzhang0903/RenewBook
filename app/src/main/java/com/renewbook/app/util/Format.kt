package com.renewbook.app.util

import java.time.LocalDate

/** 20600 -> "¥206"，2050 -> "¥20.50" */
fun formatMoney(cents: Long): String {
    val sign = if (cents < 0) "-" else ""
    val abs = kotlin.math.abs(cents)
    val yuan = abs / 100
    val fen = abs % 100
    return if (fen == 0L) "$sign¥$yuan" else "$sign¥$yuan.${fen.toString().padStart(2, '0')}"
}

fun formatMoneyFull(cents: Long): String {
    val sign = if (cents < 0) "-" else ""
    val abs = kotlin.math.abs(cents)
    val yuan = abs / 100
    val fen = abs % 100
    return "$sign¥$yuan.${fen.toString().padStart(2, '0')}"
}

fun formatDate(date: LocalDate): String = "${date.monthValue} 月 ${date.dayOfMonth} 日"

fun formatDateFull(date: LocalDate): String =
    "${date.year} 年 ${date.monthValue} 月 ${date.dayOfMonth} 日"

fun weekdayLabel(date: LocalDate): String {
    val labels = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    return labels[date.dayOfWeek.value - 1]
}

/** "还有 3 天" / "今天到期" / "过期 4 天" */
fun dueRelativeLabel(days: Long): String = when {
    days > 0L -> "还有 $days 天"
    days == 0L -> "今天到期"
    else -> "过期 ${-days} 天"
}

/** 单条订阅金额上限：1 亿分 = 100 万元，够用也绝不会溢出 */
const val MAX_AMOUNT_CENTS: Long = 100_000_000L

/** 金额输入框最多允许 10 个字符（9999999.99） */
const val MAX_AMOUNT_INPUT_LENGTH = 10

/**
 * 把「元」文本转成「分」。非法、负数、超过上限都返回 null，
 * 用字符串解析而不是 Double，避免小数精度和超长数字的问题。
 */
fun parseYuanToCents(input: String): Long? {
    val trimmed = input.trim().replace("¥", "").replace(",", "")
    if (trimmed.isEmpty() || trimmed.length > MAX_AMOUNT_INPUT_LENGTH) return null
    if (!trimmed.matches(Regex("""\d{0,9}(\.\d{0,2})?"""))) return null
    val parts = trimmed.split(".")
    val yuan = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return null
    val fen = parts.getOrNull(1).orEmpty().padEnd(2, '0').ifEmpty { "00" }.toLongOrNull() ?: return null
    val cents = yuan * 100 + fen
    if (cents <= 0 || cents > MAX_AMOUNT_CENTS) return null
    return cents
}

/** 输入时过滤：只留数字和一个小数点，最多两位小数 */
fun sanitizeAmountInput(raw: String): String {
    val cleaned = raw.filter { it.isDigit() || it == '.' }
    if (cleaned.count { it == '.' } > 1) return cleaned.dropLast(1)
    val dot = cleaned.indexOf('.')
    val limited = if (dot >= 0 && cleaned.length - dot - 1 > 2) cleaned.substring(0, dot + 3) else cleaned
    return limited.take(MAX_AMOUNT_INPUT_LENGTH)
}
