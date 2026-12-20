package com.renewbook.app.ui.components

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** 一个分段的实测几何：相对内容区原点的 x 与宽度 */
private data class SegmentMetrics(val x: Dp, val width: Dp)

/**
 * 上一次画出来的胶囊位置 / 宽度。
 *
 * 底栏在离开首页时会被整块移除、回来时重新挂载，composition 里的状态全部归零：
 * 胶囊要等第一次布局测量完才画得出来，于是返回界面后会有**一帧没有胶囊**，
 * 看起来就是「液态玻璃一瞬间消失」。把几何记在进程级缓存里，重新挂载的第一帧
 * 就能按原位把胶囊画出来。
 */
private object DockPillCache {
    @Volatile var xPx: Float = 0f
    @Volatile var widthPx: Int = 0
    @Volatile var valid: Boolean = false
}

/** 记下当前胶囊几何，供下次重新挂载时第一帧就画在正确位置 */
private fun rememberPill(xPx: Float, width: Dp, density: androidx.compose.ui.unit.Density) {
    DockPillCache.xPx = xPx
    val widthPx = with(density) { width.toPx() }
    if (widthPx > 0f) DockPillCache.widthPx = widthPx.toInt()
    DockPillCache.valid = DockPillCache.widthPx > 0
}

/**
 * 轻震节流。
 *
 * 一次操作只给两下：按下一下、跨过分界一下（最多再加一下松手）。
 * 以前拖动每跨过一个分界都震、而且拖动事件本身也可能反复触发，滑一下能震十几下。
 */
private class HapticGate {
    var lastMillis: Long = -10_000L
}

/** 短促的「咔哒」：系统 SEGMENT_TICK（安卓 10+ 都有），拿不到就退回 VIRTUAL_KEY */
private fun tick(view: View, gate: HapticGate) {
    val now = SystemClock.elapsedRealtime()
    if (now - gate.lastMillis < 90L) return
    gate.lastMillis = now
    runCatching {
        view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
    }.onFailure {
        runCatching { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
    }
}

/**
 * iOS 26 风格的液态玻璃分段滑块（GlassSegmentedSlider）。
 *
 * 材质复用 Kyant backdrop（和悬浮底栏同一套，无新依赖）。
 *
 * 文字只有一层：整排字固定不动、不跟胶囊走、不被折射。
 * 胶囊始终采样一张纯色背板（不采样文字），所以不会出现"字被拉出毛边压在字上"的重影。
 * 按住时整排字一起轻微淡出，再淡回 —— 这就是"字泡进玻璃"的观感，不会有第二份字。
 *
 * “电磁铁”：
 * · 静置：**和底栏同一块液体玻璃**——浅色 surface 30% / 深色 surfaceVariant 24%、
 *   模糊 7dp、折射位移 30dp、色散常开。只比外框实一档，看得出被选中、又不跟外框割裂；
 * · 按住：胶囊吸起（1.14），表面色掉到 8%/6%、模糊降到 1dp、折射位移 46dp、打开边缘色散，
 *   像吹起来的泡泡；四组参数都在 200ms 内补间，松手原路退回磨砂；
 * · 拖动：胶囊用 Animatable + spring 追手指（不是 1:1 贴着），因此有明显的阻尼滞后；
 * · 松手：从当前位置弹簧吸附，不回到原点。
 *
 * ⚠️ 只能在「页面录制图层」外面用（根布局里），否则会采样到自己而闪退。
 *
 * @param itemCount 分段数量
 * @param selectedIndex 当前选中项（受控）
 * @param onSelect 选中回调
 * @param onLifted 按住/松开时回调，调用方据此放大整个控制器
 * @param content 每个分段的内容
 */
@Composable
fun GlassSegmentedSlider(
    itemCount: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    onLifted: (Boolean) -> Unit = {},
    content: @Composable (index: Int, selected: Boolean) -> Unit
) {
    if (itemCount <= 0) return

    val density = LocalDensity.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    // 按下态交给点击手势自己的 InteractionSource 维护，不再手写 pressed：
    // 拖动抢走点击手势时按压态会自动结束，不会出现「卡在按住态」的白色闪块。
    val pressedNow by interaction.collectIsPressedAsState()
    // 按压态加 90ms 缓释（拖动中立即生效）：
    // 手指离开和「选中项切换」往往落在同一帧，胶囊会「放大 → 瞬间回弹 → 又开始吸附」抽一下。
    // 拖动时不能让按压态拖着不走，所以 dragging 一为真就直接是按住态。
    var pressed by remember { mutableStateOf(false) }
    LaunchedEffect(pressedNow) {
        if (pressedNow) {
            pressed = true
        } else {
            delay(90)
            pressed = false
        }
    }
    val gate = remember { HapticGate() }
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val scope = rememberCoroutineScope()

    val metrics = remember(itemCount) { mutableStateMapOf<Int, SegmentMetrics>() }
    var contentWidthPx by remember { mutableFloatStateOf(0f) }

    // 胶囊位置：只有这一个真值来源。Animatable 让拖动带阻尼、松手能接着吸附。
    // 重挂载时从上次的位置起画，第一帧就是对的，不会有「胶囊消失一帧」。
    val restoredGeometry = remember { DockPillCache.valid }
    val pillX = remember { Animatable(if (restoredGeometry) DockPillCache.xPx else 0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    var dragStartPx by remember { mutableFloatStateOf(0f) }
    var committed by remember { mutableIntStateOf(selectedIndex) }
    var firstLayout by remember { mutableStateOf(true) }

    val safeIndex = selectedIndex.coerceIn(0, itemCount - 1)
    val target = metrics[safeIndex]
    // 还没测量完时用上次的宽度：重挂载的第一帧就能把胶囊画出来
    val pillWidth = target?.width ?: with(density) { DockPillCache.widthPx.toDp() }
    val pillWidthState = rememberUpdatedState(pillWidth)
    val selectedState = rememberUpdatedState(safeIndex)
    val onLiftedState = rememberUpdatedState(onLifted)

    // 「电磁铁」吸起量：点击按下 或 拖动中，任意一个为真就一直吸着，松手才弹回
    val lifted = dragging || pressed
    val lift by animateFloatAsState(
        targetValue = if (lifted) 1.14f else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 620f),
        label = "seg-lift"
    )

    // ── 静置 = 磨砂，按下 = 液态玻璃 ─────────────────────────────────
    // iOS 26 的分段控件平时是一块**有厚度的磨砂玻璃**：底色够实、模糊够厚、边缘只是柔化，
    // 不会把背景清清楚楚透出来；只有按住/拖动时才"吹成泡泡"——变薄、变透、折射变强、出彩虹边。
    // 四个材质参数都做补间，按下和松手都是渐变，不会有一帧硬切。
    val glassSpec = tween<Float>(durationMillis = 200, easing = FastOutSlowInEasing)
    // 和底栏外框用**同一块材质**：浅色 surface、深色 surfaceVariant。
    // 深色下如果还用白，21% 的白叠在深底上会变成一层发灰的牛奶膜，这就是"深色没法看"的原因。
    val pillTint = if (dark) scheme.surfaceVariant else scheme.surface
    val surfaceAlpha by animateFloatAsState(
        targetValue = when {
            dark && lifted -> 0.07f
            // 静置只比底栏外框（16%/20%）实一点：看得出"被选中"，又跟外框是同一块玻璃
            dark -> 0.24f
            lifted -> 0.08f
            else -> 0.30f
        },
        animationSpec = glassSpec,
        label = "seg-surface"
    )
    val blurRadius by animateDpAsState(
        targetValue = if (lifted) 1.dp else 7.dp,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "seg-blur"
    )
    val lensHeight by animateDpAsState(
        targetValue = if (lifted) 20.dp else 18.dp,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "seg-lens-height"
    )
    val lensAmount by animateDpAsState(
        targetValue = if (lifted) 46.dp else 30.dp,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "seg-lens-amount"
    )

    // 只在状态真的变化时通知外层一次：外层据此放大整块控制器、震一下。
    // 不能在拖动里每帧回调，否则外层动画被反复打断，看起来又在抖。
    LaunchedEffect(lifted) {
        onLiftedState.value(lifted)
    }

    fun targetPxOf(index: Int): Float? =
        metrics[index]?.let { with(density) { it.x.toPx() } }

    // 外部改选中 / 松手：从当前位置吸附到目标
    LaunchedEffect(safeIndex, dragging, metrics.size) {
        if (dragging) return@LaunchedEffect
        val dest = targetPxOf(safeIndex) ?: return@LaunchedEffect
        if (firstLayout) {
            pillX.snapTo(dest)
            firstLayout = false
        } else {
            pillX.animateTo(dest, spring(dampingRatio = 0.8f, stiffness = 400f))
        }
        rememberPill(pillX.value, pillWidth, density)
    }

    LiquidBackdrop(
        modifier = modifier.fillMaxWidth().height(height),
        shape = CircleShape,
        tint = if (dark) scheme.surfaceVariant else scheme.surface,
        // 更透：能看见底下的内容，仍有模糊托着可读性
        surfaceAlpha = if (dark) 0.20f else 0.16f,
        blurRadius = 6.dp,
        lensHeight = 24.dp,
        lensAmount = 34.dp,
        // 整条底栏玻璃也开色散：边缘是按真实页面像素散开的彩虹，不是画上去的环
        chromaticAberration = true
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .onSizeChanged { contentWidthPx = it.width.toFloat() }
        ) {
            if (pillWidth > 0.dp) {
                // 胶囊：只负责玻璃本身。吸起时更薄、更透、折射更强、色散更明显。
                // 放大以中心为原点，上下各溢出 3dp，底栏玻璃比内容区高 8dp，所以不会出框
                Box(
                    modifier = Modifier
                        .offset { IntOffset(pillX.value.roundToInt(), 0) }
                        .width(pillWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = lift
                            scaleY = lift
                            transformOrigin = TransformOrigin.Center
                        }
                ) {
                    LiquidBackdrop(
                        modifier = Modifier.fillMaxSize(),
                        // 采**页面背板**（和底栏玻璃同一张，恒定不变，不会因为按下而换层）：
                        // · 页面里有真实内容（卡片、图标、色块），lens 的色散才有东西可散，
                        //   边缘才会出肥皂泡那种五彩边 —— 采纯色底是永远散不出颜色的；
                        // · 不采文字层，所以字不会被拉出毛边叠成重影。
                        vibrancy = false,
                        shape = CircleShape,
                        tint = pillTint,
                        // 静置 30%（浅）/ 24%（深）：只比底栏外框实一档，两者是同一块材质；
                        // 按下 8% / 6%：几乎全透，只剩折射和彩虹边
                        surfaceAlpha = surfaceAlpha,
                        // 静置 7dp：和底栏外框同一档，背景是能看出来的柔化；
                        // 按下 1dp：几乎不糊，靠 lens 的折射去"扭曲"真实像素
                        blurRadius = blurRadius,
                        lensHeight = lensHeight,
                        lensAmount = lensAmount,
                        // 静置也留色散，和底栏那块玻璃保持一致（它一直是开的）；
                        // 按住时折射位移翻倍，彩虹边跟着变强
                        chromaticAberration = true
                    ) {
                        Box(Modifier.fillMaxSize())
                    }
                }

                // 白色高光描边：跟着胶囊一起浮动
                Box(
                    modifier = Modifier
                        .offset { IntOffset(pillX.value.roundToInt(), 0) }
                        .width(pillWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = lift
                            scaleY = lift
                            transformOrigin = TransformOrigin.Center
                        }
                        .border(
                            width = 1.dp,
                            // 深色下白边要收着点，否则一圈亮边像描了白漆
                            color = Color.White.copy(
                                alpha = when {
                                    lifted -> if (dark) 0.34f else 0.38f
                                    dark -> 0.18f
                                    else -> 0.24f
                                }
                            ),
                            shape = CircleShape
                        )
                )
            }

            // 文字层：固定不动的一排字，画在胶囊上面（胶囊只是玻璃，不承担文字）
            SegmentLabelRow(
                itemCount = itemCount,
                selectedIndex = safeIndex,
                active = lifted,
                onMeasure = { index, metrics2 -> metrics[index] = metrics2 },
                content = content
            )

            // 手势层：点按 + 拖动并联
            //
            // 「白色闪一下」的根因有两个，都在这一版修掉：
            // ① 拖动里每帧写 pressed = true / false，按压态和拖动状态互相打架，
            //    胶囊的玻璃与采样层在同一帧里反复重建 → 整块白闪。
            //    现在按压态只由点击手势通过 InteractionSource 发出，拖动只有 dragging。
            // ② 以前按一下还要换采样背板（纯色层 ⇄ 文字层），换背板等于把玻璃里的
            //    采样图层整块重录，第一帧就是白的。现在永远只有一张纯色背板。
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(itemCount) {
                        detectTapGestures(
                            onPress = {
                                // 按下：发出按压态（胶囊吸起）+ 一下轻震
                                val press = PressInteraction.Press(it)
                                interaction.emit(press)
                                tick(view, gate)
                                tryAwaitRelease()
                                interaction.emit(PressInteraction.Release(press))
                            },
                            onTap = { offset ->
                                val index = indexAt(metrics, offset.x, density)
                                if (index != selectedState.value) {
                                    onSelect(index)
                                }
                            }
                        )
                    }
                    .pointerInput(itemCount) {
                        detectDragGestures(
                            onDragStart = {
                                dragging = true
                                dragAccum = 0f
                                dragStartPx = pillX.value
                                committed = selectedState.value
                                tick(view, gate)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccum += dragAmount.x
                                val widthPx = with(density) { pillWidthState.value.toPx() }
                                val max = (contentWidthPx - widthPx).coerceAtLeast(0f)
                                val wanted = (dragStartPx + dragAccum).coerceIn(0f, max)
                                // 阻尼：弹簧追手指，约落后 80~120ms，不会瞬间贴上去
                                scope.launch {
                                    pillX.animateTo(
                                        wanted,
                                        spring(dampingRatio = 0.72f, stiffness = 420f)
                                    )
                                }

                                val index = nearestIndex(metrics, wanted + widthPx / 2f, density)
                                if (index != committed) {
                                    committed = index
                                    // 换页本身走动画，这里只给一下轻震，且节流
                                    tick(view, gate)
                                    onSelect(index)
                                }
                            },
                            onDragEnd = {
                                dragging = false
                                rememberPill(pillX.value, pillWidthState.value, density)
                            },
                            onDragCancel = {
                                dragging = false
                            }
                        )
                    }
            )
        }
    }
}

/** 点按落点所在（或最近）的分段：用实测坐标，RTL 自动正确 */
private fun indexAt(
    metrics: Map<Int, SegmentMetrics>,
    xPx: Float,
    density: androidx.compose.ui.unit.Density
): Int {
    var best = 0
    var bestDistance = Float.MAX_VALUE
    metrics.forEach { (index, m) ->
        val start = with(density) { m.x.toPx() }
        val end = start + with(density) { m.width.toPx() }
        val distance = when {
            xPx < start -> start - xPx
            xPx > end -> xPx - end
            else -> 0f
        }
        if (distance < bestDistance) {
            bestDistance = distance
            best = index
        }
    }
    return best
}

/** 最靠近某个中心位置的分段 */
private fun nearestIndex(
    metrics: Map<Int, SegmentMetrics>,
    centerPx: Float,
    density: androidx.compose.ui.unit.Density
): Int {
    var best = 0
    var bestDistance = Float.MAX_VALUE
    metrics.forEach { (index, m) ->
        val start = with(density) { m.x.toPx() }
        val end = start + with(density) { m.width.toPx() }
        val d = abs(centerPx - (start + end) / 2f)
        if (d < bestDistance) {
            bestDistance = d
            best = index
        }
    }
    return best
}

/**
 * 文字栏：每个分段一个盒子，固定不动，**不跟胶囊走、不被折射**。
 *
 * 以前这一排会被录进背板让胶囊折射，结果字被拉出一圈毛边压在同一个字上，
 * 看起来就是「液态重影」。现在只画一层，按住时整排一起略微变淡。
 */
@Composable
private fun SegmentLabelRow(
    itemCount: Int,
    selectedIndex: Int,
    active: Boolean,
    onMeasure: (Int, SegmentMetrics) -> Unit,
    content: @Composable (index: Int, selected: Boolean) -> Unit
) {
    val density = LocalDensity.current
    Row(modifier = Modifier.fillMaxSize()) {
        for (index in 0 until itemCount) {
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned { coords ->
                        val m = SegmentMetrics(
                            x = with(density) { coords.positionInParent().x.toDp() },
                            width = with(density) { coords.size.width.toDp() }
                        )
                        onMeasure(index, m)
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        // 按住时整排一起淡一点（字变淡、位置不动）：这就是「泡进玻璃」的观感，
                        // 而且永远只有这一份字，不会叠出重影
                        alpha = when {
                            selected && active -> 0.72f
                            selected -> 1f
                            else -> if (active) 0.42f else 0.6f
                        }
                    }
                ) {
                    content(index, selected)
                }
            }
        }
    }
}
