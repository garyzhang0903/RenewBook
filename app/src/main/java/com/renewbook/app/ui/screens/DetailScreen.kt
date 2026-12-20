package com.renewbook.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renewbook.app.ui.components.screenBackdrop
import com.renewbook.app.model.BookData
import com.renewbook.app.model.Cycle
import com.renewbook.app.model.Subscription
import com.renewbook.app.ui.components.GlassButton
import com.renewbook.app.ui.components.ConfirmSheet
import com.renewbook.app.ui.components.IconAction
import com.renewbook.app.ui.components.RowDivider
import com.renewbook.app.ui.components.SectionHeader
import com.renewbook.app.ui.components.SettingRow
import com.renewbook.app.ui.components.SurfaceCard
import com.renewbook.app.ui.components.pressHaptic
import com.renewbook.app.util.dueRelativeLabel
import com.renewbook.app.util.formatDate
import com.renewbook.app.util.formatDateFull
import com.renewbook.app.util.formatMoney
import com.renewbook.app.util.formatMoneyFull
import com.renewbook.app.util.weekdayLabel
import java.time.LocalDate

@Composable
fun DetailScreen(
    data: BookData,
    id: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMarkPaid: () -> Unit,
    onUndoPaid: () -> Unit,
    onRenewAgain: () -> Unit,
    onDelete: () -> Unit
) {
    val today = remember { LocalDate.now() }
    val sub = data.find(id)
    var showConfirm by remember { mutableStateOf(false) }
    var showUndo by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showRenewAgain by remember { mutableStateOf(false) }

    if (sub == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("这条订阅已经不在了", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val justPaid = data.records.any { it.subscriptionId == id && it.paidDate == today }
    val canUndo = data.records.any { it.subscriptionId == id }

    // 弹层放在 LazyColumn 外面，才不会被录进背板（否则玻璃采样到自己这一帧）
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .screenBackdrop()
            .statusBarsPadding()
    ) {
    // 返回小圆点固定在页面最顶层：不随列表滚动，翻到哪都在原位
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconAction(
            icon = Icons.Filled.ArrowBack,
            contentDescription = "返回",
            onClick = onBack
        )
        Text(
            text = "订阅详情",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f).padding(start = 4.dp)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp)
    ) {
        if (justPaid) {
            item {
                // 和顶部玻璃提醒同一套结构：左边圆形图标、中间正文、右边胶囊操作
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = "已续费，下一期 ${formatDate(sub.nextDue)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f))
                            .clickable { showUndo = true }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "撤销这笔",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        if (sub.recordOnly) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "只记录：不会提醒，也不计入待续订和本月支出",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        item { HeroSection(sub = sub, today = today) }

        item {
            SectionHeader(title = "续费设置")
        }

        item {
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                SettingRow(
                    label = "续费周期",
                    hint = if (sub.autoRenew) "到期自动顺延" else "到期后等你手动续",
                    value = sub.cycleLabel
                )
                RowDivider()
                SettingRow(
                    label = "下次续费",
                    value = "${formatDateFull(sub.nextDue)} ${weekdayLabel(sub.nextDue)}"
                )
                RowDivider()
                SettingRow(
                    label = "提前提醒",
                    hint = if (sub.repeatReminder) "没续费就每 3 天再提醒一次" else "只提醒一次",
                    value = if (sub.remindDaysBefore == 0) "到期当天" else "提前 ${sub.remindDaysBefore} 天"
                )
                RowDivider()
                SettingRow(
                    label = "自动续费",
                    value = if (sub.autoRenew) "已开启" else "已关闭"
                )
                RowDivider()
                SettingRow(
                    label = "通知提醒",
                    hint = if (sub.recordOnly) "只记录，不提醒" else if (sub.notificationsEnabled) null else "不会发这条订阅的提醒",
                    value = if (sub.notificationsEnabled) "已开启" else "不通知"
                )
            }
        }

        item { SectionHeader(title = "记录") }

        item {
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                SettingRow(
                    label = "累计支出",
                    hint = "已续 ${sub.paidCount} 次",
                    value = formatMoneyFull(sub.totalPaidCents)
                )
                RowDivider()
                SettingRow(
                    label = "最近一次续费",
                    value = sub.lastPaidOn?.let { formatDate(it) } ?: "还没有记录"
                )
                if (sub.note.isNotBlank()) {
                    RowDivider()
                    SettingRow(label = "备注", value = sub.note)
                }
            }
        }

        item {
            // 第二行：所有非主操作都收在这里，主操作（标记已续费 / 重新续费）用右下角的悬浮玻璃按钮
            Row(
                modifier = Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) { Text("修改设置") }
                OutlinedButton(
                    onClick = { showDelete = true },
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("删除") }
            }
            if (canUndo) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable { showUndo = true }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "撤销上一次续费标记",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // 给浮在底部的玻璃主按钮腾出位置（按钮 56dp + 12dp 边距 + 安全区）
            Spacer(Modifier.height(84.dp))
        }
    }
    }

    // 悬浮液态玻璃主按钮：内容从它下面滚过去
    if (sub.recordOnly) {
        GlassButton(
            routeKey = "detail",
            text = "重新续费",
            onClick = { showRenewAgain = true }
        )
    } else {
        GlassButton(
            routeKey = "detail",
            text = "标记已续费",
            onClick = { showConfirm = true }
        )
    }
    }

    if (showConfirm) {
        ConfirmSheet(
            title = "确认已续费「${sub.name}」？",
            message = "确认后会记下这笔支出，提醒顺延到下一期。点错了可以撤销。",
            confirmLabel = "确认已续费",
            onConfirm = {
                onMarkPaid()
                showConfirm = false
            },
            onDismiss = { showConfirm = false },
            extra = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(14.dp)
                ) {
                    FactRow("扣款日期", formatDateFull(sub.nextDue))
                    Spacer(Modifier.height(8.dp))
                    FactRow("金额", formatMoneyFull(sub.amountCents))
                    Spacer(Modifier.height(8.dp))
                    FactRow("下次续费", formatDateFull(sub.advance(sub.nextDue)))
                }
            }
        )
    }

    if (showUndo) {
        ConfirmSheet(
            title = "撤销这次续费标记？",
            message = "「${sub.name}」会回到待续费，${formatDate(sub.nextDue)} 的提醒继续保留，这笔支出也会从记录里撤回。",
            confirmLabel = "撤销并恢复",
            destructive = true,
            onConfirm = {
                onUndoPaid()
                showUndo = false
            },
            onDismiss = { showUndo = false }
        )
    }

    if (showRenewAgain) {
        ConfirmSheet(
            title = "重新续费「${sub.name}」？",
            message = "会转成正常订阅，续费日顺延到下一期，并重新开始提醒。",
            confirmLabel = "确认重新续费",
            onConfirm = {
                showRenewAgain = false
                onRenewAgain()
            },
            onDismiss = { showRenewAgain = false }
        )
    }

    if (showDelete) {
        ConfirmSheet(
            title = "删除「${sub.name}」？",
            message = "删除后它的续费提醒和支出记录都会一起清掉。删完 15 秒内可以点「撤销」找回。",
            confirmLabel = "确认删除",
            destructive = true,
            onConfirm = {
                showDelete = false
                onBack()
                onDelete()
            },
            onDismiss = { showDelete = false }
        )
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HeroSection(sub: Subscription, today: LocalDate) {
    val days = sub.daysUntil(today)
    val periodDays = when (sub.cycle) {
        Cycle.MONTHLY -> 30
        Cycle.QUARTERLY -> 91
        Cycle.HALF_YEARLY -> 182
        Cycle.YEARLY -> 365
        Cycle.CUSTOM -> sub.customDays
    }.coerceAtLeast(1)
    val remaining = days.coerceIn(0L, periodDays.toLong()).toFloat()
    val sweep = 360f * (remaining / periodDays.toFloat())
    val track = MaterialTheme.colorScheme.surfaceVariant
    val accent = if (days < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary

    SurfaceCard(modifier = Modifier.pressHaptic()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = sub.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(132.dp)) {
                    val strokeWidth = 9.dp.toPx()
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    drawArc(
                        color = track,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (days < 0) "${-days}" else "$days",
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        fontSize = 28.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (days < 0) "天前到期" else "天后到期",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formatMoney(sub.amountCents),
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    fontSize = 28.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = " / ${sub.cycleLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatDateFull(sub.nextDue)} ${weekdayLabel(sub.nextDue)} · ${dueRelativeLabel(days)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
