package com.renewbook.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * 页面背板：整页内容录进一个图层，浮在上面的液态玻璃（底栏、返回圆钮、菜单）采样它做模糊 + 折射。
 *
 * 只有一层：页面里不允许再申请第二层「子背板」——那会让采样源和屏幕对不上，
 * 玻璃看起来是错位的，也更容易在个别机型上出图形层问题。
 */
val LocalPageBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/**
 * 当前组合是否在「被录制的页面图层」里面。
 *
 * 这是防止自采样的最后一道保险：玻璃只要在录制图层内部，采样就等于把自己这一帧
 * 画进自己——画面错乱，甚至直接闪退（1.6.0、1.8.0 两次闪退都是这个）。
 * 根布局在被 layerBackdrop 包住的内容里把它设成 true，[LiquidBackdrop] 看到
 * 为 true 就直接退化成静态玻璃，不再读背板。就算以后有人把玻璃放错位置，
 * 也只会「不好看」，不会崩。
 */
val LocalInRecordedLayer = staticCompositionLocalOf { false }

/**
 * 「页面背板是否真的录到内容了」。
 *
 * 冷启动时第一帧背板是空的：这时候建出来的玻璃节点采样不到任何东西，只会画成一层
 * 几乎看不见的薄膜（浅色模式下层是近白的，看起来就是「底栏玻璃消失了」），
 * 而且之后**没有任何东西会让它重画**（内容没变、尺寸没变，绘制缓存不会失效），
 * 所以就一直是没玻璃的样子，直到从二级页返回、底栏重新挂载才恢复。
 *
 * 解决办法：背板没就绪之前不许创建玻璃节点（这一帧只画内容，不画玻璃、也不会闪白），
 * 等录制图层布局完成 + 两帧后再让它第一次被组合出来 —— 新节点采样一定拿得到内容。
 */
val LocalBackdropReady = compositionLocalOf { true }

/**
 * 建一个「页面背板」。官方教程的写法是 rememberLayerBackdrop { drawRect(bg); drawContent() }：
 * 先铺一层不透明底色，再把内容画进去——否则底栏采到的是透明的空图层，
 * 玻璃就只剩一层半透明白，完全看不到折射。
 */
@Composable
fun rememberPageBackdrop(background: Color): LayerBackdrop {
    val onDraw: ContentDrawScope.() -> Unit = remember(background) {
        {
            drawRect(background)
            drawContent()
        }
    }
    return rememberLayerBackdrop(onDraw = onDraw)
}
