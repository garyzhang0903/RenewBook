package com.renewbook.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * 重压（长按）矩形框时的轻震：优先用 Android 11+ 的 CONFIRM 反馈，
 * 低版本退回 LONG_PRESS，手机会用线性马达给出一下短促的震动。
 */
@Composable
fun Modifier.pressHaptic(): Modifier {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    return this.pointerInput(Unit) {
        detectTapGestures(
            onLongPress = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching {
                        view.performHapticFeedback(
                            HapticFeedbackConstants.CONFIRM,
                            HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
                        )
                    }
                }
            }
        )
    }
}
