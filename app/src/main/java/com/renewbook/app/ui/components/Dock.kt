package com.renewbook.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class DockTab { Home, Overdue }

/**
 * 悬浮液态玻璃底栏。
 *
 * 结构：左边是 [GlassSegmentedSlider]（首页 / 过期，iOS 26 那种独立胶囊滑块），
 * 右边是独立的新建圆钮，两者平级、中间留 10dp。
 *
 * 「电磁铁」：按住滑块时整块控制器轻微放大（1.03），滑块胶囊自己再吸起（1.06），
 * 松手一起弹回。放大是在根布局的 contentAlignment 中心做的（见 [FloatingDock] 的 scale），
 * 左右各留出 16dp + 额外边距，放大后也不会超出屏幕、不会压到旁边的圆钮。
 */
@Composable
fun FloatingDock(
    active: DockTab,
    onHome: () -> Unit,
    onOverdue: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = if (active == DockTab.Home) 0 else 1

    // 控制器是否被「吸起」：只有滑块按下时才算
    var lifted by remember { mutableStateOf(false) }
    // 整块控制器的放大：稍微滞后一点，和胶囊的吸起错开，看着像被拔起来
    val hugScale by animateFloatAsState(
        targetValue = if (lifted) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 300f),
        label = "dock-hug"
    )

    Row(
        modifier = modifier
            .navigationBarsPadding()
            // 两边留 24dp：放大 1.03 之后仍然在屏幕里，也不会贴边
            .padding(horizontal = 24.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = hugScale
                scaleY = hugScale
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassSegmentedSlider(
            itemCount = 2,
            selectedIndex = selected,
            onSelect = { index ->
                if (index == 0) onHome() else onOverdue()
            },
            // 震动统一由滑块自己给（一次操作两下，带节流）。
            // 这里再震一下就是「一按震两下」，所以只同步放大状态。
            onLifted = { state -> lifted = state },
            modifier = Modifier.weight(1f)
        ) { index, isSelected ->
            DockLabel(
                label = if (index == 0) "首页" else "过期",
                icon = if (index == 0) Icons.Filled.Home else Icons.Filled.DateRange,
                active = isSelected
            )
        }

        // 新建：和分段滑块同一种液态玻璃（同一个 LiquidBackdrop 配方），只是形状是圆的。
        // 按住滑块时它跟着整块一起放大，但间距留得够，不会和滑块叠在一起。
        AddButton(onClick = onAdd)
    }
}

/**
 * 新建圆钮：和左侧分段滑块**同一套玻璃**，风格才统一。
 *
 * 它就是底栏的一部分，画在根布局里（录制图层外面），和滑块同级——
 * 所以能正常采样页面背板做折射，不存在「采到自己」的问题。
 * 玻璃参数直接抄滑块：表面色 30%/34%、模糊 7dp、折射带 22dp、位移 26dp，
 * 圆钮 56dp、圆角半径 28dp，折射带 22dp 不越界。
 */
@Composable
private fun AddButton(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 620f),
        label = "add-scale"
    )

    LiquidBackdrop(
        modifier = Modifier
            .size(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        shape = CircleShape,
        tint = if (dark) scheme.surfaceVariant else scheme.surface,
        // 更透：和滑块同一档，能透出页面内容
        surfaceAlpha = if (dark) 0.20f else 0.16f,
        blurRadius = 6.dp,
        lensHeight = 24.dp,
        lensAmount = 34.dp,
        // 和左边滑块同一套：边缘色散来自 lens 的真实采样，不是画上去的光环
        chromaticAberration = true
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "添加订阅",
                // 和滑块里选中的图标同色系：主色，不是高饱和填充上的白字
                tint = scheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun DockLabel(
    label: String,
    icon: ImageVector,
    active: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    // 选中用主色，未选中用正文色的次级；透明度由 GlassSegmentedSlider 统一压到 60%
    val content by animateColorAsState(
        targetValue = if (active) scheme.primary else scheme.onSurface,
        animationSpec = tween(160),
        label = "dock-label"
    )
    Row(
        modifier = Modifier.padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = content,
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** 让底栏高度和分段滑块对齐（56dp），别的页面写占位时也用这个值 */
val DockHeight = 56.dp
