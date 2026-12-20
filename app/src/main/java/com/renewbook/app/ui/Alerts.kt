package com.renewbook.app.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 一次性的顶部提醒（删除、撤销、导入失败这类结果反馈）。
 *
 * 所有提示都从这里发，样式统一由根布局的 [com.renewbook.app.ui.components.TopAlert] 画：
 * 不管从哪个页面触发，都是同一颗玻璃胶囊、同一个位置、同一个消失时机。
 */
data class AlertMessage(
    val id: Long,
    val text: String,
    val actionLabel: String? = null,
    val action: (() -> Unit)? = null,
    val durationMillis: Long = 15_000L
)

object Alerts {
    private var counter = 0L
    private val _state = MutableStateFlow<AlertMessage?>(null)
    val state: StateFlow<AlertMessage?> = _state

    fun show(
        text: String,
        actionLabel: String? = null,
        action: (() -> Unit)? = null,
        durationMillis: Long = 15_000L
    ) {
        counter += 1
        _state.value = AlertMessage(counter, text, actionLabel, action, durationMillis)
    }

    fun clear() {
        _state.value = null
    }
}
