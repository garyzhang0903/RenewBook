package com.renewbook.app.model

/** 外观：跟随系统 / 浅色 / 深色 */
enum class ThemeMode(val storageValue: Int, val label: String) {
    SYSTEM(0, "跟随系统"),
    LIGHT(1, "浅色"),
    DARK(2, "深色");

    companion object {
        fun from(value: Int): ThemeMode = entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}
