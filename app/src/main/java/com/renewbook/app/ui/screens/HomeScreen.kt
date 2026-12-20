package com.renewbook.app.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renewbook.app.ui.components.screenBackdrop
import com.renewbook.app.model.BookData
import com.renewbook.app.model.Subscription
import com.renewbook.app.ui.components.AmberInk
import com.renewbook.app.ui.components.BrandAvatar
import com.renewbook.app.ui.components.DotMenuButton
import com.renewbook.app.ui.components.DotMenuCard
import com.renewbook.app.ui.components.bubbleRim
import com.renewbook.app.ui.components.glassCircle
import com.renewbook.app.ui.components.EmptyState
import com.renewbook.app.ui.components.PillChip
import com.renewbook.app.ui.components.RowDivider
import com.renewbook.app.ui.components.SectionHeader
import com.renewbook.app.ui.components.SurfaceCard
import com.renewbook.app.ui.components.pressHaptic
import com.renewbook.app.util.dueRelativeLabel
import com.renewbook.app.util.formatDate
import com.renewbook.app.util.formatMoney
import com.renewbook.app.util.formatMoneyFull
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    data: BookData,
    onOpen: (String) -> Unit,
    onOpenOverdue: () -> Unit,
    onAdd: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val today = remember { LocalDate.now() }
    val upcoming = remember(data, today) { data.upcoming(today) }
    val overdue = remember(data, today) { data.overdue(today) }
    // 只记录：日期已过去的算「过期记录」，日期在今天的还有的单独一栏，避免建完就从首页消失
    val overdueRecords = remember(data, today) { data.overdueRecords(today) }
    val futureRecords = remember(data, today) { data.futureRecords(today) }
    val pendingSpend = remember(data, today) { data.pendingSpendThisMonth(today) }
    val paidSpend = remember(data, today) { data.paidThisMonth(today) }
    var menuOpen by remember { mutableStateOf(false) }
    // 列表滚远一点才显示「回到顶部」，免得平时挡着内容
    val listState = rememberLazyListState()
    val showToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }

    Box(Modifier.fillMaxSize().screenBackdrop()) {
        LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 140.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "${today.year} 年 ${today.monthValue} 月",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "续费",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                // 右上角留给浮在最上层的小圆点，这里只占位
                Spacer(Modifier.width(52.dp))
            }
        }

        if (data.subscriptions.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Filled.DateRange,
                    title = "还没有订阅",
                    text = "把每个月的会员记下来，到期前会提醒你，不用再翻账单。",
                    actionLabel = "添加第一个订阅",
                    onAction = onAdd
                )
            }
        } else {
            item {
                HeroCard(
                    monthSpend = pendingSpend,
                    paidSpend = paidSpend,
                    pendingCount = upcoming.size,
                    nextDays = upcoming.firstOrNull()?.daysUntil(today)
                )
            }

            item {
                SectionHeader(title = "即将到期") {
                    Text(
                        text = "按扣款日排序",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (upcoming.isEmpty()) {
                item {
                    SurfaceCard(modifier = Modifier.pressHaptic()) {
                        Text(
                            text = "这个月没有待续费的订阅",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                item {
                    SurfaceCard(modifier = Modifier.pressHaptic()) {
                        upcoming.forEachIndexed { index, sub ->
                            if (index > 0) RowDivider()
                            UpcomingRow(
                                subscription = sub,
                                today = today,
                                index = index,
                                onClick = { onOpen(sub.id) }
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "已过期") {
                    if (overdueRecords.isNotEmpty()) {
                        Text(
                            text = "其中只记录 ${overdueRecords.size} 条",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                if (overdue.isEmpty() && overdueRecords.isEmpty()) {
                    SurfaceCard(modifier = Modifier.pressHaptic()) {
                        Text(
                            text = "一项都没过期，很稳。以前过期的旧会员，新建订阅时打开「只记录」就能补一条，不会再提醒。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    SurfaceCard(modifier = Modifier.pressHaptic()) {
                        var first = true
                        overdue.forEachIndexed { index, sub ->
                            if (!first) RowDivider()
                            first = false
                            UpcomingRow(
                                subscription = sub,
                                today = today,
                                index = index,
                                onClick = { onOpen(sub.id) }
                            )
                        }
                        overdueRecords.forEachIndexed { index, sub ->
                            if (!first) RowDivider()
                            first = false
                            RecordRow(
                                subscription = sub,
                                today = today,
                                index = index + overdue.size,
                                onClick = { onOpen(sub.id) }
                            )
                        }
                    }
                }
            }

            if (futureRecords.isNotEmpty()) {
                item {
                    SectionHeader(title = "记录") {
                        Text(
                            text = "日期还没到，不会被当成过期",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    SurfaceCard(modifier = Modifier.pressHaptic()) {
                        futureRecords.forEachIndexed { index, sub ->
                            if (index > 0) RowDivider()
                            RecordRow(
                                subscription = sub,
                                today = today,
                                index = index,
                                onClick = { onOpen(sub.id) }
                            )
                        }
                    }
                }
            }
        }
    }

        // 固定在页面最顶层的小圆点：不随列表滚动（以前它放在列表第一项里，一滚就没了）
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 10.dp, end = 20.dp)
        ) {
            DotMenuButton(open = menuOpen, onClick = { menuOpen = !menuOpen })
        }

        // 一键回到顶部：订阅多了滚到下面时出现
        if (showToTop) {
            val scope = rememberCoroutineScope()
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 96.dp)
                    .size(46.dp)
                    .glassCircle(tint = MaterialTheme.colorScheme.surface)
                    // 这个钮在录制图层里采不到背板，用按角度的彩虹光边给出流光溢彩
                    .bubbleRim()
                    .clip(CircleShape)
                    .clickable {
                        scope.launch { listState.animateScrollToItem(0) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = "回到顶部",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // 右上角小圆点弹出的菜单：真液态玻璃，由弹层槽位画在录制图层外面
        if (menuOpen) {
            DotMenuCard(
                onDismiss = { menuOpen = false },
                items = listOf(
                    "存储" to onOpenStorage,
                    "设置" to onOpenSettings,
                    "关于" to onOpenAbout
                )
            )
        }
    }
}

@Composable
private fun HeroCard(
    monthSpend: Long,
    paidSpend: Long,
    pendingCount: Int,
    nextDays: Long?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1B3149), Color(0xFF2F4B66), Color(0xFF2C4E63))
                )
            )
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "本月预计支出",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatMoney(monthSpend),
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        fontSize = 36.sp,
                        lineHeight = 42.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            if (nextDays != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = when {
                            nextDays > 0 -> "$nextDays 天后扣款"
                            nextDays == 0L -> "今天扣款"
                            else -> "已过期 ${-nextDays} 天"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.16f)))
        Spacer(Modifier.height(14.dp))

        Row {
            Column(Modifier.weight(1f)) {
                Text(
                    "待续订",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f)
                )
                Text(
                    text = "$pendingCount 项",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "本月已续",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f)
                )
                Text(
                    text = formatMoneyFull(paidSpend),
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun UpcomingRow(
    subscription: Subscription,
    today: LocalDate,
    index: Int,
    onClick: () -> Unit
) {
    val days = subscription.daysUntil(today)
    val overdue = days < 0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BrandAvatar(text = subscription.name, index = index)
        Column(Modifier.weight(1f)) {
            Text(
                text = subscription.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (overdue) {
                    "应续 ${formatDate(subscription.nextDue)} · ${subscription.cycleLabel}"
                } else {
                    "${subscription.cycleLabel} · ${formatDate(subscription.nextDue)} 扣款"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatMoney(subscription.amountCents),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            val chip = when {
                overdue -> Triple(
                    dueRelativeLabel(days),
                    MaterialTheme.colorScheme.error,
                    MaterialTheme.colorScheme.onError
                )

                days <= 3 -> Triple(
                    dueRelativeLabel(days),
                    Color(0xFFFDF0D9),
                    AmberInk
                )

                else -> Triple(
                    dueRelativeLabel(days),
                    MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PillChip(text = chip.first, container = chip.second, content = chip.third)
        }
    }
}

/** 只记录的过期条目：灰色标签，写明「只记录」不提醒 */
@Composable
private fun RecordRow(
    subscription: Subscription,
    today: LocalDate,
    index: Int,
    onClick: () -> Unit
) {
    val days = subscription.daysUntil(today)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BrandAvatar(text = subscription.name, index = index + 1)
        Column(Modifier.weight(1f)) {
            Text(
                text = subscription.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatDate(subscription.nextDue)} 已过期 · 只记录，不提醒",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatMoney(subscription.amountCents),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            PillChip(
                text = "只记录 · 过期 ${-days} 天",
                container = MaterialTheme.colorScheme.surfaceVariant,
                content = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
