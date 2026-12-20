package com.renewbook.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.renewbook.app.data.BookRepository
import com.renewbook.app.data.SettingsRepository
import com.renewbook.app.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.renewbook.app.ui.DeepLink
import com.renewbook.app.ui.RenewBookRoot
import com.renewbook.app.ui.SettingsViewModel
import com.renewbook.app.ui.theme.RenewBookTheme

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        maybeAskNotificationPermission()
        handleIntent(intent)

        // 启动时按「自动清理」设置清一次
        lifecycleScope.launch {
            val cleanup = SettingsRepository(this@MainActivity).cleanup.first()
            BookRepository(this@MainActivity)
                .purgeExpired(cleanup.expiredSubDays, cleanup.handledRecordDays)
        }

        setContent {
            val settingsViewModel: SettingsViewModel = viewModel()
            val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            RenewBookTheme(darkTheme = darkTheme) {
                RenewBookRoot()
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: android.content.Intent?) {
        val incoming = intent ?: return
        val id = incoming.getStringExtra(EXTRA_SUB_ID) ?: return
        incoming.removeExtra(EXTRA_SUB_ID)
        DeepLink.openSubscription(id)
    }

    private fun maybeAskNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    companion object {
        const val EXTRA_SUB_ID = "sub_id"
    }
}
