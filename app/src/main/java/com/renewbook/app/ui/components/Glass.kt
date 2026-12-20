package com.renewbook.app.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.renewbook.app.ui.LocalBackdropReady
import com.renewbook.app.ui.LocalInRecordedLayer
import com.renewbook.app.ui.LocalPageBackdrop

private val glassLightStart = Offset.Zero
private val glassLightEnd = Offset(900f, 1400f)

/**
 * 真实液态玻璃需要 Android 13（RuntimeShader / API 33）以上：折射用的是 AGSL 着色器。
 * Android 12 只有模糊，12 以下退化成静态玻璃。
 */
val isLiquidGlassSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * 总开关：出问题时把这里改成 false，全 App 立刻退回静态玻璃（不需要改任何调用点）。
 * 现在只有悬浮底栏走真玻璃，它画在录制图层外面，是官方教程验证过的用法。
 */
private const val REAL_GLASS_ENABLED = true

/**
 * 液态玻璃（Kyant backdrop，按官方教程的最小安全配方）：
 *
 * ⚠️ 只用 vibrancy + blur + lens 这条被官方 demo 验证过的链路。
 * 色散（chromaticAberration）、球面鼓包（depthEffect）、Highlight、InnerShadow
 * 都是可选的额外 RuntimeShader / 阴影通道，在部分机型上会编译失败直接闪退，
 * 所以默认全部关闭，需要时按调用点显式打开。
 *
 * ⚠️ 这个组件只能画在「页面背板图层外面」（比如悬浮底栏），
 * 放进被 layerBackdrop 记录的内容里会采样到自己这一帧，会出画甚至崩。
 *
 * 原描述：
 *
 * 采样页面背板 → vibrancy() 提彩度 → blur() 模糊 → lens() 边缘折射（水滴/透镜鼓包）
 * → 表面色 → Highlight 高光 + InnerShadow 内阴影。
 *
 * 效果顺序按官方文档必须是 颜色滤镜 ⇒ 模糊 ⇒ 折射，否则模糊会把折射糊掉。
 *
 * @param lensHeight 折射带的高度（离边缘多远开始鼓），必须 ≤ 圆角半径（胶囊 = 高度的一半）
 * @param lensAmount 折射位移，越大水珠感越强，必须 ≤ 短边
 * @param depthEffect 把内容往中心拉，做出球面鼓包感
 * @param chromaticAberration 色散（边缘彩虹），iOS 26 那个味道
 * @param layerBlock 只作用于这块玻璃和它的内容、不影响背板（做按压缩放用）
 */
@Composable
fun LiquidBackdrop(
    modifier: Modifier = Modifier,
    /** 采样哪块背板：默认页面背板；传 null 表示用默认值，这里用不到 */
    backdropOverride: LayerBackdrop? = null,
    /** 采样文字这类高对比内容时关掉提彩度，否则字会发糊 */
    vibrancy: Boolean = true,
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Color = Color.White,
    surfaceAlpha: Float = 0.26f,
    blurRadius: Dp = 6.dp,
    lensHeight: Dp = 20.dp,
    lensAmount: Dp = 28.dp,
    depthEffect: Boolean = false,
    chromaticAberration: Boolean = false,
    highlight: Highlight? = null,
    innerShadow: InnerShadow? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    // 没有页面背板（低版本 / 不在页面里）就直接画静态玻璃：
    // 不读图层、不建 GraphicsLayer、不碰 RuntimeShader，避免个别机型上图形层出问题导致闪退
    val defaultBackdrop: LayerBackdrop? = LocalPageBackdrop.current
    // 指定了背板就用指定的（例如分段滑块要折射「被盖住的那块文字」），
    // 它本来就是为这个玻璃单独录的一层，所以不受 insideRecordedLayer 限制
    val customBackdrop = backdropOverride
    val backdrop: LayerBackdrop? = customBackdrop ?: defaultBackdrop
    // 在录制图层里面（页面的普通内容里）一律退化成静态玻璃：读背板就是采自己
    val insideRecordedLayer = LocalInRecordedLayer.current && customBackdrop == null
    if (!REAL_GLASS_ENABLED || backdrop == null || !isLiquidGlassSupported || insideRecordedLayer) {
        Box(modifier.glassSurface(shape = shape, tint = tint, alpha = 0.94f)) { content() }
        return
    }
    // 冷启动这一帧背板里可能还没有内容：这时候画出来的玻璃只是「一层透明薄膜」，
    // 浅色模式下就等于玻璃消失；而且它之后不会被自动重画（内容没变、尺寸没变）。
    // 所以背板没就绪时**根本不建玻璃节点**，只画内容 —— 等背板录好内容再第一次组合出来。
    // 不画静态玻璃是因为静态玻璃在浅色下接近纯白，会变成「白光闪一下」。
    val backdropReady = LocalBackdropReady.current
    if (!backdropReady) {
        Box(modifier = modifier) { content() }
        return
    }
    // 万一就绪信号来早了一两帧（背板坐标还没挂上，drawBackdrop 会直接跳过不画），
    // 这里再推动几次重绘兜底：读一下 tick 就让这块玻璃重画一遍。
    var redrawTick by remember(backdrop) { mutableIntStateOf(0) }
    LaunchedEffect(backdrop) {
        repeat(2) { withFrameNanos { } }
        redrawTick++
        repeat(2) { withFrameNanos { } }
        redrawTick++
    }
    val density = LocalDensity.current
    val effects: BackdropEffectScope.() -> Unit =
        remember(density, blurRadius, lensHeight, lensAmount, depthEffect, chromaticAberration, vibrancy) {
            val blurPx = with(density) { blurRadius.toPx() }
            val heightPx = with(density) { lensHeight.toPx() }
            val amountPx = with(density) { lensAmount.toPx() }
            // 具名局部变量再返回：紧跟 with(...) { } 的尾随 lambda 会被当成 with 的第二个参数
            val block: BackdropEffectScope.() -> Unit = {
                if (vibrancy) vibrancy()
                blur(blurPx)
                lens(heightPx, amountPx, depthEffect, chromaticAberration)
            }
            block
        }
    val surface: DrawScope.() -> Unit = remember(tint, surfaceAlpha) {
        { drawRect(tint.copy(alpha = surfaceAlpha)) }
    }
    val shapeBlock: () -> Shape = remember(shape) { { shape } }
    val highlightBlock: (() -> Highlight?)? = remember(highlight) {
        if (highlight != null) { { highlight } } else null
    }
    val innerShadowBlock: (() -> InnerShadow?)? = remember(innerShadow) {
        if (innerShadow != null) { { innerShadow } } else null
    }

    Box(
        modifier = modifier
            // 在绘制阶段读 redrawTick：Compose 会把它记成依赖，值一变就让这块玻璃重画，
            // 既不重挂载、也不换渲染路径。（读一下就够了，没有别的副作用）
            .drawBehind { redrawTick }
            .drawBackdrop(
            backdrop = backdrop,
            shape = shapeBlock,
            effects = effects,
            highlight = highlightBlock,
            innerShadow = innerShadowBlock,
            layerBlock = layerBlock,
            onDrawSurface = surface
        )
    ) {
        content()
    }
}

/**
 * 肥皂泡光边：没有色散着色器的地方（页面录制图层里的静态玻璃小钮）也有"流光溢彩"。
 *
 * 和透镜色散同一个道理 —— **按角度**上色，而不是一圈等亮的特效：
 * 上缘偏白（顶光）、右上品红、右下青、左下黄绿，中间用全透明隔开，
 * 所以看上去是"从某个方向散出来的彩虹边"。用的是 1dp 的 `border`，
 * 不改尺寸、不用动画、不刷新，不会增加每帧开销。
 */
fun Modifier.bubbleRim(shape: Shape = RoundedCornerShape(percent = 50)): Modifier = this
    .border(
        width = 1.dp,
        brush = Brush.sweepGradient(
            0.00f to Color(0xFFFFFFFF),
            0.10f to Color(0x00FFFFFF),
            0.20f to Color(0xFFFF80D0),
            0.30f to Color(0x00FF80D0),
            0.42f to Color(0xFF80E6FF),
            0.52f to Color(0x0080E6FF),
            0.64f to Color(0xFFB8FF80),
            0.74f to Color(0x00B8FF80),
            0.86f to Color(0xFFFFF080),
            0.96f to Color(0x00FFF080),
            1.00f to Color(0x00FFFFFF)
        ),
        shape = shape
    )

/**
 * 静态玻璃表面：给「采样不到背板」的地方用（弹层、页面里的固定小控件），
 * 小尺寸下和真玻璃几乎看不出差别，还省一次图层录制。
 */
fun Modifier.glassSurface(
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Color = Color.White,
    alpha: Float = 0.94f
): Modifier = this
    .shadow(
        elevation = 24.dp,
        shape = shape,
        ambientColor = Color(0x332F4B66),
        spotColor = Color(0x402F4B66)
    )
    .clip(shape)
    .background(
        Brush.linearGradient(
            colors = listOf(
                tint.copy(alpha = alpha),
                tint.copy(alpha = (alpha - 0.05f).coerceAtLeast(0.6f))
            ),
            start = glassLightStart,
            end = glassLightEnd
        )
    )
    .border(
        width = 1.dp,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.18f)
            )
        ),
        shape = shape
    )

/** 深色主题下白色高光会发灰，改用「上浅下暗」的描边 */
private fun isDarkGlass(tint: Color): Boolean =
    (0.299f * tint.red + 0.587f * tint.green + 0.114f * tint.blue) < 0.5f

/**
 * 小尺寸静态玻璃圆钮：上缘高光 + 下缘内阴影，模拟玻璃的厚度。
 */
fun Modifier.glassCircle(
    tint: Color,
    alpha: Float = 0.82f
): Modifier = this
    .shadow(
        elevation = 8.dp,
        shape = RoundedCornerShape(percent = 50),
        ambientColor = Color(0x2A2F4B66),
        spotColor = Color(0x332F4B66)
    )
    .clip(RoundedCornerShape(percent = 50))
    .background(
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDarkGlass(tint)) 0.16f else 0.55f),
                tint.copy(alpha = alpha),
                tint.copy(alpha = (alpha - 0.12f).coerceAtLeast(0.5f))
            ),
            start = Offset(0f, 0f),
            end = Offset(120f, 160f)
        )
    )
    .border(
        width = 1.dp,
        brush = Brush.linearGradient(
            colors = if (isDarkGlass(tint)) {
                listOf(
                    Color.White.copy(alpha = 0.26f),
                    Color.White.copy(alpha = 0.06f),
                    Color.Black.copy(alpha = 0.20f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color.White.copy(alpha = 0.10f),
                    Color.Black.copy(alpha = 0.06f)
                )
            }
        ),
        shape = RoundedCornerShape(percent = 50)
    )
