package com.renewbook.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.renewbook.app.ui.components.screenBackdrop
import com.renewbook.app.model.BookData
import com.renewbook.app.model.PaymentRecord
import com.renewbook.app.model.Subscription
import com.renewbook.app.ui.components.BrandAvatar
import com.renewbook.app.ui.components.PillChip
import com.renewbook.app.ui.components.RowDivider
import com.renewbook.app.ui.components.SectionHeader
import com.renewbook.app.ui.components.SurfaceCard
import com.renewbook.app.ui.components.bubbleRim
import com.renewbook.app.ui.components.glassCircle
import com.renewbook.app.ui.components.pressHaptic
import com.renewbook.app.util.dueRelativeLabel
import com.renewbook.app.util.formatDate
import com.renewbook.app.util.formatMoney
import com.renewbook.app.util.formatMoneyFull
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun OverdueScreen(
    data: BookData,
    onOpen: (String) -> Unit
) {
    val today = remember { LocalDate.now() }
    val overdue = remember(data, today) { data.overdue(today) }
    // 只记录的历史账目：不参与「待处理」，单独列在下面，免得和待处理重复
    val records = remember(data, today) { data.overdueRecords(today) }
    val handled = remember(data) { data.handledOverdue().sortedByDescending { it.paidDate } }
    val pendingTotal = overdue.sumOf { it.amountCents }

    // 订阅多了也有一键回顶
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .screenBackdrop()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 140.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "过期记录",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f).padding(start = 4.dp)
                )
            }
        }

        item {
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = if (overdue.isEmpty()) "没有待处理的过期" else "${overdue.size} 项没续上" + if (records.isNotEmpty()) " · 另有 ${records.size} 条记录" else "",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (overdue.isEmpty()) "所有订阅都按时续上了" else
                                "合计 ${formatMoneyFull(pendingTotal)} · 补齐后可以标记已续费",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { SectionHeader(title = "待处理") }
        item {
            if (overdue.isEmpty()) {
                SurfaceCard(modifier = Modifier.pressHaptic()) {
                    Text(
                        text = "这里会显示超过续费日还没标记的订阅。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                SurfaceCard(modifier = Modifier.pressHaptic()) {
                    overdue.forEachIndexed { index, sub ->
                        if (index > 0) RowDivider()
                        OverdueRow(sub = sub, today = today, index = index, onClick = { onOpen(sub.id) })
                    }
                }
            }
        }

        if (records.isNotEmpty()) {
            item { SectionHeader(title = "只记录") }
            item {
                SurfaceCard(modifier = Modifier.pressHaptic()) {
                    records.forEachIndexed { index, sub ->
                        if (index > 0) RowDivider()
                        OverdueRow(sub = sub, today = today, index = index + overdue.size, onClick = { onOpen(sub.id) })
                    }
                }
            }
        }

        item { SectionHeader(title = "已处理") }
        item {
            if (handled.isEmpty()) {
                SurfaceCard(modifier = Modifier.pressHaptic()) {
                    Text(
                        text = "补续过的订阅会留在这里，方便对账。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                SurfaceCard(modifier = Modifier.pressHaptic()) {
                    handled.forEachIndexed { index, record ->
                        if (index > 0) RowDivider()
                        HandledRow(record = record, index = index, onClick = { onOpen(record.subscriptionId) })
                    }
                }
            }
        }
    }

    if (showToTop) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 96.dp)
                .size(46.dp)
                .glassCircle(tint = MaterialTheme.colorScheme.surface)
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
    }
}

@Composable
private fun OverdueRow(sub: Subscription, today: LocalDate, index: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BrandAvatar(sub.name, index)
        Column(Modifier.weight(1f)) {
            Text(
                text = sub.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "应续 ${formatDate(sub.nextDue)} · ${sub.cycleLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatMoney(sub.amountCents),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            PillChip(
                text = dueRelativeLabel(sub.daysUntil(today)),
                container = MaterialTheme.colorScheme.error,
                content = MaterialTheme.colorScheme.onError
            )
        }
    }
}

@Composable
private fun HandledRow(record: PaymentRecord, index: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BrandAvatar(record.name, index + 2)
        Column(Modifier.weight(1f)) {
            Text(
                text = record.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatDate(record.paidDate)} 补续 · 应续 ${formatDate(record.dueDate)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatMoney(record.amountCents),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            PillChip(
                text = "已续费",
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}
