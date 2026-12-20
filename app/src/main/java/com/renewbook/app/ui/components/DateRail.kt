package com.renewbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renewbook.app.util.formatDateFull
import com.renewbook.app.util.weekdayLabel
import java.time.LocalDate

/**
 * 横向日期选择栏：一次显示 21 天，左右翻页；选中日期填主色。
 */
@Composable
fun DateRailSheet(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
    /** 允许选已经过去的日期（记录旧账、只记录项目用） */
    allowPast: Boolean = false
) {
    val today = remember { LocalDate.now() }
    val earliest = remember(allowPast, today) {
        if (allowPast) today.minusDays(3650) else today
    }
    var selected by remember { mutableStateOf(initial) }
    var windowStart by remember {
        val base = if (initial.isBefore(today)) initial.minusDays(3) else initial.minusDays(3)
        mutableStateOf(if (base.isBefore(earliest)) earliest else base)
    }
    val days = remember(windowStart) { (0 until 21).map { windowStart.plusDays(it.toLong()) } }

    GlassSheet(onDismiss = onDismiss) {
        Text(
            text = "选择日期",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconAction(
                icon = Icons.Filled.KeyboardArrowLeft,
                contentDescription = "往前 21 天",
                modifier = Modifier.size(40.dp),
                glass = false,
                onClick = {
                    val next = windowStart.minusDays(21)
                    windowStart = if (next.isBefore(earliest)) earliest else next
                }
            )
            Text(
                text = "${windowStart.year} 年 ${windowStart.monthValue} 月",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            IconAction(
                icon = Icons.Filled.KeyboardArrowRight,
                contentDescription = "往后 21 天",
                modifier = Modifier.size(40.dp),
                glass = false,
                onClick = { windowStart = windowStart.plusDays(21) }
            )
        }

        Spacer(Modifier.height(4.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(days) { day ->
                DayCell(
                    day = day,
                    today = today,
                    selected = day == selected,
                    onClick = { selected = day }
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "${formatDateFull(selected)} · ${weekdayLabel(selected)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) { Text("取消") }
            Button(
                onClick = { onConfirm(selected) },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = CircleShape
            ) { Text("确定") }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    today: LocalDate,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isToday = day == today
    val container = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val sub = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
    else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .width(48.dp)
            .height(70.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .border(1.dp, if (selected) container else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = weekdayLabel(day).replace("周", ""),
            fontSize = 11.sp,
            color = sub,
            lineHeight = 14.sp
        )
        Text(
            text = day.dayOfMonth.toString(),
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = content,
            lineHeight = 22.sp
        )
        Text(
            text = if (isToday) "今天" else "",
            fontSize = 10.sp,
            color = sub,
            lineHeight = 13.sp
        )
    }
}

@Composable
fun SmallPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        Text(text, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
    }
}
