package com.renewbook.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 弹层槽位（portal）。
 *
 * 弹层如果直接画在页面内容里，就会落在「页面录制图层」内部，
 * 液态玻璃采样等于把自己这一帧画进自己——画面错乱，甚至直接崩。
 * 所以弹层不自己画：页面把内容投递到这里，由根布局渲染在录制图层**外面**
 *（和悬浮底栏同一层），玻璃就能正常采样页面背板。
 *
 * 关键约束（1.8.0 点进页面就闪退的根因）：
 * 投递的那份内容必须是在**页面作用域**里抓好的 `@Composable` lambda。
 * 直接存一个 lambda 到 State 里会让根布局每帧重新组装内容，
 * 页面里拿到的 CompositionLocal（MaterialTheme）在重组时可能已经失效。
 * 现在的用法是 `rememberUpdatedState(content)`：lambda 本身在页面作用域里挂载，
 * 根布局只是把它调用出来，不会再重新组装它的函数体。
 */
@Stable
class OverlayHost {

    var sheet: (@Composable () -> Unit)? by mutableStateOf(null)
        private set

    /**
     * 底部悬浮操作条（保存 / 标记已续费这类主按钮）。
     * 和 sheet 分开一个槽位：主按钮常驻，弹层只是临时盖上来。
     */
    var bottom: (@Composable () -> Unit)? by mutableStateOf(null)
        private set

    /** 投递主按钮的是哪个路由（add / edit / detail）：根布局据此决定要不要画，
     *  页面换场时不会两个页面的按钮互相顶掉 */
    var bottomRoute: String? by mutableStateOf(null)
        private set

    /** 顶部提醒（独立的槽位：它要能盖在弹层上面，也不能被弹层顶掉） */
    var alert: (@Composable () -> Unit)? by mutableStateOf(null)
        private set

    /** 页面底部（首页 / 过期页）有没有悬浮菜单栏：弹层据此抬高，避免叠在一起 */
    var dockVisible: Boolean by mutableStateOf(false)

    private var owner: Any? = null
    private var bottomOwner: Any? = null
    private var alertOwner: Any? = null

    /** 投递弹层内容；同一个宿主同一时间只显示一个弹层，后来者覆盖 */
    fun show(token: Any, content: @Composable () -> Unit) {
        owner = token
        sheet = content
    }

    fun showBottom(token: Any, routeKey: String, content: @Composable () -> Unit) {
        bottomOwner = token
        bottomRoute = routeKey
        bottom = content
    }

    fun hideBottom(token: Any) {
        if (bottomOwner === token) {
            bottomOwner = null
            bottomRoute = null
            bottom = null
        }
    }

    fun showAlert(token: Any, content: @Composable () -> Unit) {
        alertOwner = token
        alert = content
    }

    fun hideAlert(token: Any) {
        if (alertOwner === token) {
            alertOwner = null
            alert = null
        }
    }

    /** 只清理自己投递的那一份，避免误关别人刚打开的弹层 */
    fun hide(token: Any) {
        if (owner === token) {
            owner = null
            sheet = null
        }
    }
}

/** 为 null 时表示不在根布局里，调用方要退回到本地渲染 */
val LocalOverlayHost = staticCompositionLocalOf<OverlayHost?> { null }
