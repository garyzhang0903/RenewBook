package com.renewbook.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.renewbook.app.ui.LocalOverlayHost
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.launch

val AmberInk = Color(0xFF8A5E13)

@Composable
fun avatarPalette(index: Int): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (index.mod(4)) {
        0 -> scheme.primary.copy(alpha = 0.10f) to scheme.primary
        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        2 -> Color(0xFFFDF0D9) to AmberInk
        else -> scheme.errorContainer to scheme.onErrorContainer
    }
}

@Composable
fun BrandAvatar(text: String, index: Int, modifier: Modifier = Modifier) {
    val (bg, fg) = avatarPalette(index)
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.take(1),
            color = fg,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun PillChip(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = content,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) trailing()
    }
}

/**
 * 每屏自己铺一层不透明底色 + 极淡渐变。
 * 页面切换时新页会在旧页上面滑进来，必须各画各的底，否则两层文字会叠在一起。
 */
@Composable
fun Modifier.screenBackdrop(): Modifier = this
    .background(MaterialTheme.colorScheme.background)
    .background(
        Brush.verticalGradient(
            0f to MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
            0.35f to Color.Transparent,
            0.85f to Color.Transparent,
            1f to MaterialTheme.colorScheme.secondary.copy(alpha = 0.06f)
        )
    )

@Composable
fun ScreenTopBar(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconAction(
            icon = Icons.Filled.ArrowBack,
            contentDescription = "返回",
            onClick = onBack
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp)
        )
        if (trailing != null) trailing()
    }
}

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
        content = content
    )
}

@Composable
fun SettingRow(
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    value: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun RowDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(start = 16.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    )
}

/**
 * 悬浮玻璃弹层：遮罩淡入、面板带一点回弹地上浮，面板是真液态玻璃。
 *
 * 关键：弹层**不画在页面内容里**（那会落在录制图层内部，玻璃采样到自己，
 * 之前闪退就是这么来的），而是通过 [LocalOverlayHost] 投递到根布局，
 * 由根布局渲染在录制图层外面、和悬浮底栏同一层。
 *
 * 调用点签名和以前完全一样，各页面不用改。
 */
@Composable
fun GlassSheet(
    onDismiss: () -> Unit,
    lift: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val host = LocalOverlayHost.current
    if (host == null) {
        // 不在根布局里（理论上不会发生）：直接不画，绝不自采样
        return
    }
    val token = remember { Any() }
    // 用 State 包住回调，弹层复用同一个 lambda 实例：
    // 每次重组都换新 lambda 会让 sheet 状态变化、连带根布局整棵重组
    val dismissState = rememberUpdatedState(onDismiss)
    val bodyState = rememberUpdatedState(content)
    val panel: @Composable () -> Unit = remember(token) {
        {
            SheetPanel(
                onDismiss = { dismissState.value() },
                lift = lift,
                content = bodyState.value
            )
        }
    }
    SideEffect { host.show(token, panel) }
    DisposableEffect(token) {
        onDispose { host.hide(token) }
    }
}

/** 真正画出来的那一层：由根布局调用，位置在录制图层外面 */
@Composable
private fun SheetPanel(
    onDismiss: () -> Unit,
    lift: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "glass-sheet"
    )
    val sheetAlpha = progress.coerceIn(0f, 1f)
    // 弹层开着时，系统返回键先关弹层
    BackHandler(enabled = true) { onDismiss() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .background(Color.Black.copy(alpha = 0.42f * sheetAlpha))
    ) {
        LiquidBackdrop(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                // 底栏也在的页面（首页 / 过期页）要抬到菜单栏上面，否则会叠在一起
                .padding(bottom = if (lift) 96.dp else 40.dp)
                .graphicsLayer {
                    translationY = (1f - progress) * 96.dp.toPx()
                    alpha = sheetAlpha
                }
                // 吃掉面板内部的点击，避免点面板空白处也把弹层关掉
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(28.dp),
            tint = MaterialTheme.colorScheme.surface,
            // 表面色比以前薄：色散被表面色盖住就看不见了（0.66 时几乎看不到彩虹边）。
            // 文字仍压在 0.42 的暗底上，可读性没变差。
            surfaceAlpha = 0.42f,
            blurRadius = 8.dp,
            lensHeight = 26.dp,
            lensAmount = 36.dp,
            // 和滑块同款的肥皂泡色散：圆角边缘按真实采样内容散出彩虹
            chromaticAberration = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                content = content
            )
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    text: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onAction)
                .padding(horizontal = 22.dp, vertical = 13.dp)
        ) {
            Text(
                text = actionLabel,
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

/**
 * 图标按钮。默认带一圈液态玻璃底：左上角返回键、各页顶栏操作都用它。
 */
@Composable
fun IconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glass: Boolean = true
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .then(
                if (glass) {
                    Modifier
                        .padding(2.dp)
                        .glassCircle(tint = MaterialTheme.colorScheme.surface)
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun SpacerW(width: Int) = Spacer(Modifier.width(width.dp))

/**
 * 悬浮液态玻璃主按钮：保存 / 标记已续费这类页面主操作。
 *
 * ⚠️ 和弹层一样必须通过 [LocalOverlayHost] 投递到根布局渲染。
 * 直接画在页面里会落在「页面录制图层」内部，玻璃采样到自己这一帧，必闪退
 *（1.8.0/1.8.1 点「+」和小圆点进页面就崩，就是这个原因）。
 *
 * 按钮只负责「点一下」，任何说明文字都不要挂在这里：
 * 它画在根布局的浮层里，挂上去就是一条永远浮在屏幕底部的字（1.11.0 之前的 bug）。
 * 需要解释操作的，点在 onClick 里弹 [ConfirmSheet]。
 */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    /** 这个按钮属于哪个路由（add / edit / detail），根布局按它判断该不该画 */
    routeKey: String,
    enabled: Boolean = true
) {
    val host = LocalOverlayHost.current ?: return
    val token = remember { Any() }
    val textState = rememberUpdatedState(text)
    val clickState = rememberUpdatedState(onClick)
    val enabledState = rememberUpdatedState(enabled)
    val panel: @Composable () -> Unit = remember(token) {
        {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassButtonBar(
                        text = textState.value,
                        enabled = enabledState.value,
                        onClick = { clickState.value() }
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
    SideEffect { host.showBottom(token, routeKey, panel) }
    DisposableEffect(token) {
        onDispose { host.hideBottom(token) }
    }
}

/**
 * 真正画出来的按钮：由根布局调用，位置在录制图层外面。
 *
 * 视觉：
 * · CircleShape + 现有液态玻璃材质（LiquidBackdrop，不改玻璃核心）
 * · 底下垫一层**跟随主题**的实色底：浅色是 0xFF0D1117 @ 0.75（深底压白字），
 *   深色是 0xFF1A2230 @ 0.75（深底浅字）。1.9.3 固定用深底 + 白字，
 *   日间模式白底上玻璃把字冲掉了；现在字色和底色成对取，任何主题都能读
 * · 呼吸描边：白色 alpha 0.18 ↔ 0.55，tween(1800) 无限往返（1dp 宽，会再叠一层色散）
 * · 入场 slideIn + scaleIn(0.92, spring(0.7f, 500f))，按压 scale 0.96
 * · 系统关闭动画（animationScale == 0）时全部降级成静态，不做无限动画
 *
 * 不做跑马灯、不用高饱和填充，也没有改 backdrop 的绘制逻辑。
 */
@Composable
private fun GlassButtonBar(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val haptic = LocalHapticFeedback.current
    val press = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // 系统动画缩放为 0（开发者选项 / 无障碍「移除动画」）时不要跑无限动画
    val context = LocalContext.current
    val animScale = remember {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
    }
    val animationsOff = animScale == 0f

    // 入场：slideIn + scaleIn，同一个 spring(0.7f, 500f)
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val enterProgress by animateFloatAsState(
        targetValue = if (shown || animationsOff) 1f else 0f,
        animationSpec = if (animationsOff) snap() else spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "glass-button-enter"
    )

    // 呼吸描边：0.18 ↔ 0.55，1800ms 往返；系统关动画时固定在一个中间档
    val breathAlpha = if (animationsOff) {
        0.34f
    } else {
        val transition = rememberInfiniteTransition(label = "glass-button-breath")
        val v by transition.animateFloat(
            initialValue = 0.18f,
            targetValue = 0.55f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glass-button-breath-alpha"
        )
        v
    }

    // 底色和字色成对取：浅色主题是深底白字，深色主题是深底浅字
    val underlay = if (dark) Color(0xFF1A2230) else GlassButtonUnderlay
    val label = if (dark) scheme.onSurface else Color.White

    // 按钮本体。顺序很重要：玻璃在最下面，深色遮罩盖在玻璃**上面**，最后才是文字。
    // 之前把深色底垫在玻璃下面，玻璃会把背后的页面（浅色）重新画上来，白字就看不见了。
    Box(
        modifier = Modifier
            .padding(bottom = 12.dp)
            .height(46.dp)
            .graphicsLayer {
                if (!animationsOff) {
                    // slideIn：从下方 18dp 滑上来
                    translationY = (1f - enterProgress) * 18.dp.toPx()
                    val enterScale = 0.92f + 0.08f * enterProgress
                    val pressScale = 1f - 0.04f * press.value
                    scaleX = enterScale * pressScale
                    scaleY = enterScale * pressScale
                } else {
                    val pressScale = 1f - 0.04f * press.value
                    scaleX = pressScale
                    scaleY = pressScale
                }
                alpha = if (!enabled) 0.55f else 1f
            }
            .clip(CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            press.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 720f))
                        }
                        tryAwaitRelease()
                        scope.launch {
                            press.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 420f))
                        }
                    },
                    onTap = { onClick() }
                )
            }
    ) {
        // 1. 玻璃：只负责边缘折射和一点高光
        LiquidBackdrop(
            modifier = Modifier.matchParentSize(),
            shape = CircleShape,
            tint = Color.White,
            surfaceAlpha = if (dark) 0.06f else 0.04f,
            blurRadius = 10.dp,
            lensHeight = 18.dp,
            lensAmount = 22.dp,
            chromaticAberration = true
        ) {
            Box(Modifier.fillMaxSize())
        }

        // 2. 压在玻璃上面的遮罩：保证文字永远有足够对比
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(underlay.copy(alpha = 0.75f))
        )

        // 3. 呼吸描边
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = breathAlpha),
                    shape = CircleShape
                )
        )

        // 4. 文字
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = label,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

// ── Preview ───────────────────────────────────────────────────────────────
// 悬浮主按钮在 Designer 里单独看：深色底 + 玻璃 + 呼吸描边，和浅色 / 深色两个主题各一张。

@androidx.compose.ui.tooling.preview.Preview(
    name = "GlassButton 浅色",
    showBackground = true,
    backgroundColor = 0xFFF6F8FB
)
@Composable
private fun PreviewGlassButtonLight() {
    com.renewbook.app.ui.theme.RenewBookTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassButtonBar(text = "保存订阅", enabled = true, onClick = {})
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "GlassButton 深色",
    showBackground = true,
    backgroundColor = 0xFF11161D
)
@Composable
private fun PreviewGlassButtonDark() {
    com.renewbook.app.ui.theme.RenewBookTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassButtonBar(text = "标记已续费", enabled = true, onClick = {})
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "GlassButton 禁用",
    showBackground = true,
    backgroundColor = 0xFFF6F8FB
)
@Composable
private fun PreviewGlassButtonDisabled() {
    com.renewbook.app.ui.theme.RenewBookTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassButtonBar(text = "保存修改", enabled = false, onClick = {})
        }
    }
}

/** 悬浮主按钮的垫底色：0xFF0D1117 */
private val GlassButtonUnderlay = Color(0xFF0D1117)

/**
 * 统一的确认弹窗：全 App 的「要不要做这件事」都走这一个。
 *
 * 之前每个页面各写一套玻璃弹窗，标题字号、按钮文案（取消 / 保留）、按钮顺序、
 * 危险操作的配色都不一样，看起来像两个人做的。现在只有这一个：
 * 左「取消」（描边）、右「确认」（主色；危险动作用红色），高度、间距一致。
 */
@Composable
fun ConfirmSheet(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancelLabel: String = "取消",
    destructive: Boolean = false,
    extra: (@Composable ColumnScope.() -> Unit)? = null
) {
    GlassSheet(onDismiss = onDismiss) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (extra != null) {
            Spacer(Modifier.height(16.dp))
            extra()
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) { Text(cancelLabel) }
            Button(
                onClick = onConfirm,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = CircleShape,
                colors = if (destructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) { Text(confirmLabel) }
        }
    }
}

/**
 * 顶部胶囊提醒（红色）。
 *
 * 同样通过弹层槽位画在录制图层外面：一是弹层会盖住页面时它仍要在最上面，
 * 二是只有这样才能采样到页面背板、做出真实的模糊和折射。
 */
@Composable
fun TopAlert(
    text: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    durationMillis: Long = 5_000L
) {
    val host = LocalOverlayHost.current
    if (host == null) return
    val token = remember { Any() }
    val textState = rememberUpdatedState(text)
    val actionLabelState = rememberUpdatedState(actionLabel)
    val actionState = rememberUpdatedState(onAction)
    val dismissState = rememberUpdatedState(onDismiss)
    val panel: @Composable () -> Unit = remember(token) {
        {
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { shown = true }
            val progress by animateFloatAsState(
                targetValue = if (shown) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "top-alert"
            )
            // 到点自动收掉，不挡手
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(durationMillis)
                dismissState.value?.invoke()
            }
            val errorContainer = MaterialTheme.colorScheme.errorContainer
            val scheme = MaterialTheme.colorScheme
            val dark = scheme.background.luminance() < 0.5f
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LiquidBackdrop(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = progress.coerceIn(0f, 1f)
                            alpha = p
                            translationY = (p - 1f) * 28.dp.toPx()
                            val s = 0.94f + 0.06f * p
                            scaleX = s
                            scaleY = s
                        },
                    shape = RoundedCornerShape(20.dp),
                    // 深色下用深红玻璃，浅色下用浅红玻璃，文字都压在 onErrorContainer 上
                    tint = if (dark) scheme.error else errorContainer,
                    surfaceAlpha = if (dark) 0.70f else 0.74f,
                    blurRadius = 8.dp,
                    lensHeight = 18.dp,
                    lensAmount = 26.dp,
                    chromaticAberration = true
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(scheme.error),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "!",
                                color = scheme.onError,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = textState.value,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onErrorContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        val label = actionLabelState.value
                        val action = actionState.value
                        if (label != null && action != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(scheme.error.copy(alpha = if (dark) 0.4f else 0.14f))
                                    .clickable {
                                        action()
                                        dismissState.value?.invoke()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = scheme.onErrorContainer
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { dismissState.value?.invoke() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✕",
                                color = scheme.onErrorContainer.copy(alpha = 0.7f),
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
    SideEffect { host.showAlert(token, panel) }
    DisposableEffect(token) {
        onDispose { host.hideAlert(token) }
    }
}

