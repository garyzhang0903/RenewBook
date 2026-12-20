package com.renewbook.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.renewbook.app.model.CleanupSettings
import com.renewbook.app.ui.Alerts
import com.renewbook.app.ui.ImportPreview
import com.renewbook.app.ui.StorageMessage
import com.renewbook.app.ui.StorageViewModel
import com.renewbook.app.ui.components.ConfirmSheet
import com.renewbook.app.ui.components.SectionHeader
import com.renewbook.app.ui.components.SurfaceCard
import com.renewbook.app.ui.components.screenBackdrop
import com.renewbook.app.ui.components.ScreenTopBar
import com.renewbook.app.ui.components.pressHaptic
import com.renewbook.app.ui.summaryLine
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun StorageScreen(
    onBack: () -> Unit,
    viewModel: StorageViewModel = viewModel()
) {
    val cleanup by viewModel.cleanup.collectAsStateWithLifecycle()
    val data by viewModel.data.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingImport by remember { mutableStateOf<ImportPreview?>(null) }
    var confirmClear by remember { mutableStateOf<ClearAction?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportTo(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFrom(uri) { preview -> pendingImport = preview }
    }

    // 失败类消息统一走顶部玻璃提醒；成功类不打扰（列表本身已经变了）
    LaunchedEffect(message) {
        val msg = message
        if (msg is StorageMessage.Error) {
            Alerts.show(msg.text, durationMillis = 5_000L)
            viewModel.clearMessage()
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .screenBackdrop()
            .statusBarsPadding()
    ) {
        ScreenTopBar(title = "存储", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            SectionHeader(title = "自动清理") {
                Text(
                    "过期信息会按天数自动清掉",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                Column(Modifier.padding(16.dp)) {
                    LimitRow(
                        title = "过期订阅",
                        hint = "到期后超过这么多天，就把这条订阅清掉；续费历史不受影响",
                        options = listOf(7, 15, 30, 90, 0),
                        value = cleanup.expiredSubDays,
                        onSelect = viewModel::setExpiredSubDays
                    )
                    Spacer(Modifier.height(18.dp))
                    LimitRow(
                        title = "已处理的历史记录",
                        hint = "补续过的记录超过这么多天自动清掉，没清理的一直保留",
                        options = listOf(30, 90, 180, 365, 0),
                        value = cleanup.handledRecordDays,
                        onSelect = viewModel::setHandledRecordDays
                    )
                }
            }

            SectionHeader(title = "手动清理")
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                Column(Modifier.padding(16.dp)) {
                    ActionRow(
                        title = "立即按上面的天数清理",
                        hint = "过期订阅和已处理记录各按各的天数",
                        buttonText = "清理"
                    ) { confirmClear = ClearAction.Execute }
                    Spacer(Modifier.height(14.dp))
                    ActionRow(
                        title = "清掉已处理的历史记录",
                        hint = "补续过的记录全部删除，订阅本身不动",
                        buttonText = "清理记录"
                    ) { confirmClear = ClearAction.HandledRecords }
                    Spacer(Modifier.height(14.dp))
                    ActionRow(
                        title = "清掉超过 ${cleanup.expiredSubDays} 天的过期订阅",
                        hint = "只删订阅，续费历史保留",
                        buttonText = "清理订阅"
                    ) { confirmClear = ClearAction.ExpiredSubs }
                }
            }

            SectionHeader(title = "备份") {
                Text(
                    data.summaryLine(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "导出",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "把全部订阅和续费记录存成一个 JSON 文件，存在手机里或发给自己。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { exportLauncher.launch(exportFileName()) },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) { Text("导出数据") }

                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "导入",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "从备份文件恢复。注意：导入会整份覆盖当前数据。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = CircleShape
                    ) { Text("导入数据（覆盖现有）") }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    pendingImport?.let { preview ->
        ConfirmSheet(
            title = "导入会覆盖现有数据",
            message = "现在设备上有 ${data.subscriptions.size} 个订阅、${data.records.size} 条记录，导入后会被备份文件里的内容完全替换，不能撤销。",
            confirmLabel = "覆盖导入",
            destructive = true,
            onConfirm = {
                viewModel.confirmImport(preview)
                pendingImport = null
            },
            onDismiss = { pendingImport = null },
            extra = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "备份文件内容",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${preview.subscriptionCount} 个订阅 · ${preview.recordCount} 条记录",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "待续 ${preview.pendingCount} / 过期 ${preview.expiredCount} / 已处理 ${preview.handledCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }

    confirmClear?.let { action ->
        ConfirmSheet(
            title = action.title,
            message = action.description(cleanup),
            confirmLabel = "确认清理",
            destructive = true,
            onConfirm = {
                when (action) {
                    ClearAction.Execute -> viewModel.purgeNow()
                    ClearAction.HandledRecords -> viewModel.clearHandledRecords()
                    ClearAction.ExpiredSubs -> viewModel.clearExpiredSubscriptions()
                }
                confirmClear = null
            },
            onDismiss = { confirmClear = null }
        )
    }
    }
}

/** 手动清理的三种方式：用来在确认弹窗里区分「要清哪一份」 */
private enum class ClearAction(
    val title: String
) {
    /** 按设置里的天数，把过期订阅和已处理记录一起清掉 */
    Execute("按天数清理？"),

    /** 只清补续过的历史记录，订阅本身不动 */
    HandledRecords("清掉已处理的历史记录？"),

    /** 只清超过设定天数的过期订阅，续费历史保留 */
    ExpiredSubs("清掉过期订阅？");

    fun description(cleanup: CleanupSettings): String = when (this) {
        Execute -> "过期订阅保留最近 ${cleanup.expiredSubDays} 天，" +
            "已处理记录保留最近 ${cleanup.handledRecordDays} 天，更早的会被清掉，不能撤销。"

        HandledRecords -> "补续过的历史记录会全部删除，订阅本身和续费提醒都不受影响，不能撤销。"

        ExpiredSubs -> "超过 ${cleanup.expiredSubDays} 天的过期订阅会被删掉，" +
            "续费历史保留，不能撤销。"
    }
}

@Composable
private fun LimitRow(
    title: String,
    hint: String,
    options: List<Int>,
    value: Int,
    onSelect: (Int) -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { days ->
                ChoicePill(
                    text = if (days == 0) "不清" else "$days 天",
                    active = value == days,
                    onClick = { onSelect(days) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ActionRow(
    title: String,
    hint: String,
    buttonText: String,
    onClick: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(
            onClick = onClick,
            shape = CircleShape,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) { Text(buttonText) }
    }
}

@Composable
private fun ChoicePill(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container = if (active) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.surfaceVariant
    val content = if (active) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = content,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

private fun exportFileName(): String {
    val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
    return "renewbook-backup-$stamp.json"
}
