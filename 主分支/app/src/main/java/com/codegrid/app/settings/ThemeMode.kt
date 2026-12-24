package com.codegrid.app.settings

/**
 * 外观模式。
 *
 * - [SYSTEM]：跟随系统深浅色
 * - [LIGHT]：浅色模式
 * - [DARK]：深色模式
 * - [GLASS]：透明玻璃（毛玻璃质感 + 可调透明度）
 */
enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色"),
    GLASS("glass", "透明玻璃");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}
