@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.renewbook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renewbook.app.ui.components.screenBackdrop
import com.renewbook.app.model.BookData
import com.renewbook.app.model.Cycle
import com.renewbook.app.model.Subscription
import com.renewbook.app.ui.components.DateRailSheet
import com.renewbook.app.ui.components.GlassButton
import com.renewbook.app.ui.components.GlassSheet
import com.renewbook.app.ui.components.HandySwitch
import com.renewbook.app.ui.components.IconAction
import com.renewbook.app.ui.components.RowDivider
import com.renewbook.app.ui.components.SurfaceCard
import com.renewbook.app.ui.components.pressHaptic
import com.renewbook.app.util.formatDateFull
import com.renewbook.app.util.parseYuanToCents
import com.renewbook.app.util.sanitizeAmountInput
import com.renewbook.app.util.weekdayLabel
import java.time.LocalDate
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun AddEditScreen(
    data: BookData,
    editingId: String?,
    onBack: () -> Unit,
    onSave: (Subscription) -> Unit
) {
    val existing = remember(editingId, data) { editingId?.let { data.find(it) } }

    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var amount by remember(existing?.id) {
        mutableStateOf(existing?.let { (it.amountCents / 100.0).let { v -> if (v % 1.0 == 0.0) v.toInt().toString() else String.format("%.2f", v) } }.orEmpty())
    }
    var cycle by remember(existing?.id) { mutableStateOf(existing?.cycle ?: Cycle.MONTHLY) }
    var customDays by remember(existing?.id) { mutableStateOf((existing?.customDays ?: 30).toString()) }
    // 只记录：新建时也有这个开关，打开后日期默认填一个月前，并允许选过去的日期
    var recordOnly by remember(existing?.id) { mutableStateOf(existing?.recordOnly ?: false) }
    var due by remember(existing?.id) {
        mutableStateOf(existing?.nextDue ?: LocalDate.now().plusMonths(1))
    }
    var remindDays by remember(existing?.id) { mutableStateOf(existing?.remindDaysBefore ?: 3) }
    var autoRenew by remember(existing?.id) { mutableStateOf(existing?.autoRenew ?: false) }
    var repeatReminder by remember(existing?.id) { mutableStateOf(existing?.repeatReminder ?: false) }
    var notificationsEnabled by remember(existing?.id) {
        mutableStateOf(existing?.notificationsEnabled ?: true)
    }
    var note by remember(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showLeaveHint by remember { mutableStateOf(false) }
    // 字段级错误：只标到对应输入框下面，一眼就看见
    var nameError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var dateError by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    val amountAnswer = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    // 初始快照：用来判断「有没有改动过」。新建时是空表单，编辑时是原值。
    // 注意不能用 buildSubscription：新建时会随机生成 id，每帧都不一样。
    val initialSignature = remember(existing?.id) {
        formSignature(
            name = existing?.name.orEmpty(),
            amountCents = existing?.amountCents ?: 0L,
            cycle = existing?.cycle ?: Cycle.MONTHLY,
            customDays = existing?.customDays ?: 30,
            due = existing?.nextDue ?: LocalDate.now().plusMonths(1),
            remindDays = existing?.remindDaysBefore ?: 3,
            autoRenew = existing?.autoRenew ?: false,
            repeatReminder = existing?.repeatReminder ?: false,
            notificationsEnabled = existing?.notificationsEnabled ?: true,
            recordOnly = existing?.recordOnly ?: false,
            note = existing?.note.orEmpty()
        )
    }
    val currentSignature = formSignature(
        name = name.trim(),
        amountCents = parseYuanToCents(amount) ?: 0L,
        cycle = cycle,
        customDays = customDays.toIntOrNull() ?: 30,
        due = due,
        remindDays = remindDays,
        autoRenew = autoRenew,
        repeatReminder = repeatReminder,
        notificationsEnabled = notificationsEnabled,
        recordOnly = recordOnly,
        note = note.trim()
    )
    val isDirty = currentSignature != initialSignature
    val requestBack: () -> Unit = {
        focusManager.clearFocus()
        if (isDirty) showLeaveHint = true else onBack()
    }
    BackHandler(enabled = true) { requestBack() }

    val cycleLabel = when (cycle) {
        Cycle.MONTHLY -> "月"
        Cycle.QUARTERLY -> "季"
        Cycle.HALF_YEARLY -> "半年"
        Cycle.YEARLY -> "年"
        Cycle.CUSTOM -> "周期"
    }

    // 弹层要和内容划在同一个 Box 的最外层：放进去就会被一起录进背板，玻璃采到自己这一帧
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .screenBackdrop()
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconAction(
                icon = Icons.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = { requestBack() }
            )
            Text(
                text = if (existing == null) "添加订阅" else "编辑订阅",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
        ) {
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "只记录已过期的项目",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (recordOnly) {
                                "不会提醒，也不计入待续订和本月支出；日期可以选过去的"
                            } else {
                                "以前过期、又不想再被提醒的订阅，打开后只留一条记录"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HandySwitch(
                        checked = recordOnly,
                        onCheckedChange = { enabled ->
                            recordOnly = enabled
                            dateError = null
                            if (enabled && !due.isBefore(LocalDate.now())) {
                                // 打开时如果日期在未来，直接改成一个月前，省得再报错
                                due = LocalDate.now().minusMonths(1)
                            }
                            if (enabled) notificationsEnabled = false
                        }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = null
                },
                label = { Text("网站 / 服务名称") },
                placeholder = { Text("如 Netflix、iCloud+、ChatGPT Plus") },
                singleLine = true,
                isError = nameError != null,
                supportingText = {
                    val message = nameError
                    if (message != null) {
                        Text(message)
                    } else {
                        Text("同一个网站可以建多条，比如「iCloud+ 2TB」和「200GB」")
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = amount,
                onValueChange = {
                    amount = sanitizeAmountInput(it)
                    amountError = null
                },
                label = { Text("金额") },
                prefix = { Text("¥") },
                suffix = { Text("/ $cycleLabel") },
                singleLine = true,
                isError = amountError != null,
                supportingText = {
                    val message = amountError
                    if (message != null) Text(message) else Text("填数字就行，比如 67 或 9.1")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(amountAnswer)
            )

            Spacer(Modifier.height(18.dp))
            Text(
                "续费周期",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CycleChip("每月", cycle == Cycle.MONTHLY, Modifier) { cycle = Cycle.MONTHLY }
                CycleChip("每季", cycle == Cycle.QUARTERLY, Modifier) { cycle = Cycle.QUARTERLY }
                CycleChip("每半年", cycle == Cycle.HALF_YEARLY, Modifier) { cycle = Cycle.HALF_YEARLY }
                CycleChip("每年", cycle == Cycle.YEARLY, Modifier) { cycle = Cycle.YEARLY }
                CycleChip("自定义", cycle == Cycle.CUSTOM, Modifier) { cycle = Cycle.CUSTOM }
            }

            if (cycle == Cycle.CUSTOM) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = customDays,
                    onValueChange = { input -> customDays = input.filter { it.isDigit() } },
                    label = { Text("自定义周期（天）") },
                    suffix = { Text("天一次") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "下次续费日",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${formatDateFull(due)} · ${weekdayLabel(due)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        Icons.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (dateError != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = dateError.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "提前提醒",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (recordOnly) "只记录的项目不会发通知" else "到期前按这里的天数提醒你",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            if (!recordOnly) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReminderChip("关闭", !notificationsEnabled) { notificationsEnabled = false }
                    ReminderChip("当天", notificationsEnabled && remindDays == 0) {
                        remindDays = 0
                        notificationsEnabled = true
                    }
                    ReminderChip("提前 1 天", notificationsEnabled && remindDays == 1) {
                        remindDays = 1
                        notificationsEnabled = true
                    }
                    ReminderChip("提前 3 天", notificationsEnabled && remindDays == 3) {
                        remindDays = 3
                        notificationsEnabled = true
                    }
                    ReminderChip("提前 7 天", notificationsEnabled && remindDays == 7) {
                        remindDays = 7
                        notificationsEnabled = true
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (notificationsEnabled) {
                        "到期前 ${remindDays} 天发一次通知" +
                            if (repeatReminder) "，过期后每 3 天再提醒" else "，过期当天再提醒一次"
                    } else {
                        "已关闭通知：不会发这条订阅的提醒，App 里照样显示到期和过期"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(18.dp))
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("自动续费", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "默认关闭；开启后到期自动顺延，关闭则到期后等你手动续",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HandySwitch(
                        checked = autoRenew,
                        onCheckedChange = { autoRenew = it }
                    )
                }
                RowDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("到期重复提醒", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "没标记已续费时，每 3 天再提醒一次",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HandySwitch(
                        checked = repeatReminder,
                        onCheckedChange = { repeatReminder = it }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（选填）") },
                placeholder = { Text("例如：和家人共享，港区账号") },
                minLines = 3,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // 给悬浮的保存按钮留位置，滚到底也不会被压住
            Spacer(Modifier.height(92.dp))
        }
    }

    GlassButton(
        text = if (existing == null) "保存订阅" else "保存修改",
        routeKey = if (existing == null) "add" else "edit",
        onClick = {
                    val cents = parseYuanToCents(amount)
                    nameError = if (name.isBlank()) "给这个订阅起个名字吧" else null
                    amountError = when {
                        amount.isBlank() -> "还没填金额，比如 67 或 9.1"
                        cents == null -> "金额要大于 0，最多 100 万，最多两位小数"
                        else -> null
                    }
                    when {
                        recordOnly && !due.isBefore(LocalDate.now()) ->
                            dateError = "只记录请把日期改到今天之前"

                        else -> dateError = null
                    }
                    if (nameError != null || amountError != null || dateError != null) {
                        focusManager.clearFocus()
                        scope.launch {
                            scrollState.animateScrollTo(0)
                            amountAnswer.bringIntoView()
                        }
                    } else {
                        onSave(
                            buildSubscription(
                                existing = existing,
                                name = name.trim(),
                                amountCents = cents ?: 0L,
                                cycle = cycle,
                                customDays = customDays.toIntOrNull() ?: 30,
                                due = due,
                                remindDays = remindDays,
                                autoRenew = autoRenew,
                                repeatReminder = repeatReminder,
                                notificationsEnabled = notificationsEnabled,
                                recordOnly = recordOnly,
                                note = note.trim()
                            )
                        )
                    }
                },
    )

    // 有未保存的改动时点返回：玻璃弹窗确认，不直接丢内容
    if (showLeaveHint) {
        GlassSheet(onDismiss = { showLeaveHint = false }) {
            Text(
                text = if (existing == null) "还没有保存这条订阅" else "改动还没有保存",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "现在返回，这次填的内容会丢掉。可以先保存再走，也可以直接丢掉。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        showLeaveHint = false
                        onBack()
                    },
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("丢弃") }
                Button(
                    onClick = { showLeaveHint = false },
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = CircleShape
                ) { Text("继续编辑") }
            }
        }
    }

    // 弹层和内容在同一个 Box 里并列，才不会被录进背板
    if (showDatePicker) {
        DateRailSheet(
            initial = due,
            allowPast = recordOnly || existing?.recordOnly == true,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                due = picked
                dateError = null
                showDatePicker = false
            }
        )
    }
    }
}

/** 表单签名：任何一项变了就不同，用来判断有没有未保存的改动 */
private fun formSignature(
    name: String,
    amountCents: Long,
    cycle: Cycle,
    customDays: Int,
    due: LocalDate,
    remindDays: Int,
    autoRenew: Boolean,
    repeatReminder: Boolean,
    notificationsEnabled: Boolean,
    recordOnly: Boolean,
    note: String
): String = listOf(
    name,
    amountCents,
    cycle.name,
    if (cycle == Cycle.CUSTOM) customDays.coerceIn(1, 3650) else -1,
    due.toEpochDay(),
    remindDays,
    if (autoRenew) 1 else 0,
    if (repeatReminder) 1 else 0,
    if (notificationsEnabled) 1 else 0,
    if (recordOnly) 1 else 0,
    note
).joinToString("|")

private fun buildSubscription(
    existing: Subscription?,
    name: String,
    amountCents: Long,
    cycle: Cycle,
    customDays: Int,
    due: LocalDate,
    remindDays: Int,
    autoRenew: Boolean,
    repeatReminder: Boolean,
    notificationsEnabled: Boolean,
    recordOnly: Boolean,
    note: String
): Subscription = if (existing != null) {
    existing.copy(
        name = name,
        amountCents = amountCents,
        cycle = cycle,
        customDays = if (cycle == Cycle.CUSTOM) customDays.coerceIn(1, 3650) else existing.customDays,
        nextDue = due,
        remindDaysBefore = remindDays,
        autoRenew = autoRenew,
        repeatReminder = repeatReminder,
        notificationsEnabled = notificationsEnabled,
        recordOnly = recordOnly,
        note = note
    )
} else {
    Subscription(
        id = UUID.randomUUID().toString(),
        name = name,
        amountCents = amountCents,
        cycle = cycle,
        customDays = customDays.coerceIn(1, 3650),
        nextDue = due,
        remindDaysBefore = remindDays,
        autoRenew = autoRenew,
        repeatReminder = repeatReminder,
        notificationsEnabled = notificationsEnabled,
        recordOnly = recordOnly,
        note = note
    )
}

@Composable
private fun CycleChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 13.sp) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier
    )
}

@Composable
private fun ReminderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 13.sp) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        )
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface
)
