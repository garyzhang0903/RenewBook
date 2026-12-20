package com.renewbook.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renewbook.app.model.ThemeMode
import com.renewbook.app.ui.LocalOverlayHost
import kotlin.math.roundToInt

/**
 * 跟手的开关。
 *
 * 判定规则只有一条：**以手指最后停的位置为准，过半就换状态**。
 * 按下时先记住「起始状态」，拖动全程只显示位置、不提交；
 * 松手时如果最后一刻的位置和按下时不同，就提交。点一下（没真正拖动）也会按落点判断。
 *
 * 之前「滑过去能触发、滑回原位置又不触发」的原因：
 * · 越过中点那一刻就提交了，状态翻转 → 圆点被「对齐到新状态」的逻辑拽到另一端，
 *   手指往回滑时圆点已经不在手指下面了，松手时的位置再也不满足条件；
 * · 拖动过程中允许自己改写基准位置，来回滑就会出现「提交一次、再撤一次」的死循环。
 * 现在拖动期间 checked 不变，圆点只由手指驱动，所以来回滑多少次都只看松手前的位置。
 *
 * 可读性：轨道关闭态用 surfaceVariant 叠一圈描边，圆点用 onSurfaceVariant 抬比，
 * 深色下也是浅灰轨道 + 深色圆点，对比度足够。
 */
@Composable
fun HandySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    // pointerInput 的协程只在 key 变化时重建，直接闭包引用 checked 会一直读到旧值：
    // 之前的表现就是「打开之后关不掉」——处理器还以为当前是关的。
    val checkedState = rememberUpdatedState(checked)
    val density = LocalDensity.current
    val trackWidth = 52.dp
    val trackHeight = 30.dp
    val thumbSize = 24.dp
    val inset = 3.dp
    val travel = with(density) { (trackWidth - thumbSize - inset * 2).toPx() }
    val insetPx = with(density) { inset.toPx() }

    // 圆点位置（像素）：0 = 关，travel = 开。拖动时跟手，松手交给弹簧收口
    var offsetPx by remember { mutableFloatStateOf(if (checked) travel else 0f) }
    var dragging by remember { mutableStateOf(false) }
    val springPosition by animateFloatAsState(
        targetValue = offsetPx,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "switch-thumb"
    )

    // 外部改了 checked（打开「只记录」时顺带关掉通知）：圆点收拢到新的一端
    var lastChecked by remember { mutableStateOf(checked) }
    LaunchedEffect(checked) {
        if (checked != lastChecked) {
            lastChecked = checked
            if (!dragging) offsetPx = if (checked) travel else 0f
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (dragging) 1.1f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "switch-thumb-scale"
    )

    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    // 关闭态：浅色下用面底色 + 描边；深色下用更亮的灰，别和背景糊在一起
    val offTrack = if (dark) scheme.onSurface.copy(alpha = 0.30f)
    else scheme.surfaceVariant
    val onTrack = if (dark) scheme.primary.copy(alpha = 0.85f) else scheme.primary
    val trackColor by animateColorAsState(
        targetValue = if (checked) onTrack else offTrack,
        animationSpec = tween(200),
        label = "switch-track"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) scheme.primary.copy(alpha = 0f)
        else scheme.onSurface.copy(alpha = if (dark) 0.18f else 0.10f),
        animationSpec = tween(200),
        label = "switch-border"
    )
    // 圆点：关闭态用亮白（深色）或白（浅色），保证和轨道拉开
    val thumbColor = if (dark) scheme.onSurface else scheme.surface

    // 用 Compose 自带的手势检测，不自写 while(true) 循环。
    // 两个 pointerInput 并联：点按（没滑动）先被点击识别器拿到，拖动了就由拖动识别器接管。
    Box(
        modifier = modifier
            .size(trackWidth, trackHeight)
            .then(if (!enabled) Modifier.graphicsLayer { alpha = 0.45f } else Modifier)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, borderColor, CircleShape)
            .pointerInput(travel, enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { tap ->
                    // 点一下：按点击位置判断，点在右半就开，左半就关
                    val current = checkedState.value
                    val turnOn = tap.x > size.width / 2f
                    if (turnOn == current) return@detectTapGestures
                    // 点一下也要让圆点先到位，别等外部回写
                    lastChecked = turnOn
                    offsetPx = if (turnOn) travel else 0f
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(turnOn)
                }
            }
            .pointerInput(travel, enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = {
                        dragging = true
                        // 从当前状态那一端起算，手指滑到哪圆点就跟到哪
                        offsetPx = if (checkedState.value) travel else 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        offsetPx = (offsetPx + dragAmount.x).coerceIn(0f, travel)
                    },
                    // 拖动被系统打断：回到原状态，不提交
                    onDragCancel = {
                        dragging = false
                        offsetPx = if (checkedState.value) travel else 0f
                    },
                    // 松手：只看最后停在哪，过半才换，滑回原位就是「不换」
                    onDragEnd = {
                        dragging = false
                        val current = checkedState.value
                        val turnOn = offsetPx > travel / 2f
                        lastChecked = turnOn
                        offsetPx = if (turnOn) travel else 0f
                        if (turnOn != current) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCheckedChange(turnOn)
                        }
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset((insetPx + springPosition).roundToInt(), 0) }
                .align(Alignment.CenterStart)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .size(thumbSize)
                .clip(CircleShape)
                .background(thumbColor)
                .shadow(1.dp, CircleShape)
        )
    }
}

/**
 * 三段式外观滑块：拖动时滑块跟手，松手用弹簧吸附到「跟随系统 / 浅色 / 深色」。
 */
@Composable
fun ThemeModeSlider(
    value: ThemeMode,
    onValueChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val modes = remember { ThemeMode.entries.toList() }
    val lastIndex = (modes.size - 1).coerceAtLeast(1)
    val selectedIndex = modes.indexOf(value).let { if (it < 0) 0 else it }

    // 按住时用 dragFraction 跟手；松手立刻提交模式，位置改由真实模式驱动
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var committedIndex by remember { mutableStateOf<Int?>(null) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(value) { committedIndex = null }

    val restingFraction = ((committedIndex ?: selectedIndex).coerceIn(0, lastIndex)) / lastIndex.toFloat()
    val fraction by animateFloatAsState(
        targetValue = dragFraction ?: restingFraction,
        animationSpec = if (dragFraction != null) snap() else spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "theme-fraction"
    )

    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    // 轨道内边距：滑块四面都留这么多，和圆角一起看才不偏
    val inset = 4.dp
    val trackHeight = 46.dp

    val pillScale by animateFloatAsState(
        targetValue = if (dragging) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "theme-pill-scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
            .clip(CircleShape)
            .background(if (dark) scheme.onSurface.copy(alpha = 0.10f) else scheme.surfaceVariant)
            .border(
                1.dp,
                scheme.onSurface.copy(alpha = if (dark) 0.14f else 0.07f),
                CircleShape
            )
    ) {
        // 内层按同一份内边距缩进：滑块和文字都用这块区域的宽度算，不会一边贴边一边留空
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(inset)
        ) {
            val innerWidth = maxWidth
            val pillWidth = innerWidth / modes.size
            // 滑块从 0 走到「内宽 - 滑块宽」，两头都刚好留出 inset。
            // BoxWithConstraintsScope 不是 Density，toPx 必须显式拿 Density
            val travelPx = with(LocalDensity.current) { (innerWidth - pillWidth).toPx() }

            Box(
                modifier = Modifier
                    .offset { IntOffset((fraction * travelPx).roundToInt(), 0) }
                    .width(pillWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = pillScale
                        scaleY = pillScale
                    }
                    .clip(CircleShape)
                    .background(if (dark) scheme.primary.copy(alpha = 0.24f) else scheme.surface)
                    .border(
                        width = 1.dp,
                        color = if (dark) scheme.primary.copy(alpha = 0.48f)
                        else scheme.outline.copy(alpha = 0.9f),
                        shape = CircleShape
                    )
            )

            val activeIndex = (fraction * lastIndex).roundToInt().coerceIn(0, lastIndex)

            Row(
                modifier = Modifier
                    .fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                modes.forEachIndexed { index, mode ->
                    val active = index == activeIndex
                    val color by animateColorAsState(
                        targetValue = if (active) scheme.onSurface
                        else if (dark) scheme.onSurface.copy(alpha = 0.62f)
                        else scheme.onSurfaceVariant,
                        animationSpec = tween(160),
                        label = "slider-label"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            color = color,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(travelPx) {
                        detectDragGestures(
                            onDragStart = {
                                dragging = true
                                dragFraction = fraction
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragFraction = ((dragFraction ?: fraction) + dragAmount.x / travelPx)
                                    .coerceIn(0f, 1f)
                            },
                            onDragEnd = {
                                val index = ((dragFraction ?: fraction) * lastIndex)
                                    .roundToInt()
                                    .coerceIn(0, lastIndex)
                                dragging = false
                                dragFraction = null
                                committedIndex = index
                                onValueChange(modes[index])
                            },
                            onDragCancel = {
                                dragging = false
                                dragFraction = null
                            }
                        )
                    }
                    .pointerInput(modes) {
                        detectTapGestures { tap ->
                            val index = ((tap.x / size.width) * modes.size)
                                .toInt()
                                .coerceIn(0, lastIndex)
                            committedIndex = index
                            onValueChange(modes[index])
                        }
                    }
            )
        }
    }
}

/** 右上角的小圆点 */
@Composable
fun DotMenuButton(
    open: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 这个圆点在页面内容层里面，采样不到自己的背板，用静态玻璃（40dp 看不出差别）
    Box(
        modifier = modifier
            .size(40.dp)
            .glassCircle(tint = MaterialTheme.colorScheme.surface)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // 三个点：打开时点左右轻微拉开、变大一点
        val spread by animateDpAsState(
            targetValue = if (open) 4.5.dp else 3.dp,
            animationSpec = spring(dampingRatio = 0.5f, stiffness = 600f),
            label = "dot-spread"
        )
        val dotSize by animateDpAsState(
            targetValue = if (open) 4.5.dp else 4.dp,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 650f),
            label = "dot-size"
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(spread),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) {
                Box(
                    Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

/**
 * 小圆点弹出的菜单卡片：真液态玻璃（通过弹层槽位画在录制图层外面）。
 * 调用方负责定位；点外面、按返回、点任意一项都会关掉。
 */
@Composable
fun DotMenuCard(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    items: List<Pair<String, () -> Unit>>
) {
    val host = LocalOverlayHost.current
    if (host == null) return
    val token = remember { Any() }
    val dismissState = rememberUpdatedState(onDismiss)
    val itemsState = rememberUpdatedState(items)
    val panel: @Composable () -> Unit = remember(token) {
        {
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { shown = true }
            val progress by animateFloatAsState(
                targetValue = if (shown) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "dot-menu"
            )
            BackHandler(enabled = true) { dismissState.value() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { dismissState.value() } }
            ) {
                LiquidBackdrop(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 58.dp, end = 20.dp)
                        .width(184.dp)
                        .graphicsLayer {
                            val p = progress.coerceIn(0f, 1f)
                            alpha = p
                            translationY = (1f - progress) * 14.dp.toPx()
                            val s = 0.92f + 0.08f * progress
                            scaleX = s
                            scaleY = s
                            transformOrigin = TransformOrigin(1f, 0f)
                        }
                        .pointerInput(Unit) { detectTapGestures { } },
                    shape = RoundedCornerShape(20.dp),
                    tint = MaterialTheme.colorScheme.surface,
                    // 薄一点、折射更强：色散才看得出来（20dp 圆角，折射带 19dp 不越界）
                    surfaceAlpha = 0.46f,
                    blurRadius = 8.dp,
                    lensHeight = 19.dp,
                    lensAmount = 28.dp,
                    // 和滑块同款肥皂泡色散
                    chromaticAberration = true
                ) {
                    Column(Modifier.width(184.dp).padding(vertical = 6.dp)) {
                        itemsState.value.forEach { (label, action) ->
                            MenuRow(
                                text = label,
                                onClick = {
                                    dismissState.value()
                                    action()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    SideEffect { host.show(token, panel) }
    DisposableEffect(token) {
        onDispose { host.hide(token) }
    }
}

@Composable
private fun MenuRow(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
