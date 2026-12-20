package com.renewbook.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.renewbook.app.reminder.ReminderCenter
import com.renewbook.app.reminder.NotificationsPermissionFlow
import com.renewbook.app.reminder.ReminderScheduler
import com.renewbook.app.ui.SettingsViewModel
import com.renewbook.app.ui.components.ScreenTopBar
import com.renewbook.app.ui.components.SectionHeader
import com.renewbook.app.ui.components.SurfaceCard
import com.renewbook.app.ui.components.ThemeModeSlider
import com.renewbook.app.ui.components.screenBackdrop
import com.renewbook.app.ui.components.pressHaptic

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val mode by viewModel.themeMode.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var testResult by remember { mutableStateOf<Boolean?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .screenBackdrop()
            .statusBarsPadding()
    ) {
        ScreenTopBar(title = "设置", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            SectionHeader(title = "外观")
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "深色模式",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "跟随系统时，会按手机的深色设置自动切换",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    ThemeModeSlider(value = mode, onValueChange = viewModel::setThemeMode)
                }
            }
            Spacer(Modifier.height(10.dp))

            Text(
                "通知提醒",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 18.dp, bottom = 10.dp)
            )
            SurfaceCard(modifier = Modifier.pressHaptic()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "测试通知",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "立即发一条通知，确认提醒能正常送达。收不到的话多半是通知权限被关了。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val sent = ReminderCenter.sendTestNotification(context)
                            if (sent) {
                                // 顺手跑一次今天的检查，有该提醒的会一起弹出来
                                ReminderScheduler.runNow(context)
                            } else {
                                NotificationsPermissionFlow.request(context)
                            }
                            testResult = sent
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = CircleShape
                    ) {
                        Text(if (testResult == true) "已发送，再发一条" else "发送测试通知")
                    }
                    if (testResult == false) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "通知权限还没开，请在弹出的系统设置里允许「续费簿」发送通知。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}
