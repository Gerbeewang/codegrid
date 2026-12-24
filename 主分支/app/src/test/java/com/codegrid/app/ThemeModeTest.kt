package com.codegrid.app

import com.codegrid.app.settings.AppSettings
import com.codegrid.app.settings.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 外观模式与玻璃透明度设置的单元测试。
 */
class ThemeModeTest {

    @Test
    fun themeMode_fromKeyFallsBackToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("unknown"))
    }

    @Test
    fun themeMode_fromKeyResolvesAllModes() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
        assertEquals(ThemeMode.GLASS, ThemeMode.fromKey("glass"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("system"))
        assertEquals(4, ThemeMode.entries.size)
    }

    @Test
    fun glassTransparency_rangeIsSane() {
        assertTrue(AppSettings.MIN_GLASS_TRANSPARENCY in 0..AppSettings.MAX_GLASS_TRANSPARENCY)
        assertTrue(AppSettings.DEFAULT_GLASS_TRANSPARENCY in AppSettings.MIN_GLASS_TRANSPARENCY..AppSettings.MAX_GLASS_TRANSPARENCY)
    }
}
