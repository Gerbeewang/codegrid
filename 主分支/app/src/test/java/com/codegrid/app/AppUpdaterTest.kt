package com.codegrid.app

import com.codegrid.app.update.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 版本号比较与 Release 解析的单元测试。
 */
class AppUpdaterTest {

    @Test
    fun normalizeVersion_stripsPrefixAndExtractsDotted() {
        assertEquals("0.1.0", AppUpdater.normalizeVersion("v0.1.0"))
        assertEquals("1.2.3", AppUpdater.normalizeVersion("CodeGrid 1.2.3"))
        assertEquals("", AppUpdater.normalizeVersion("abc"))
    }

    @Test
    fun compareVersions_ordersCorrectly() {
        assertTrue(AppUpdater.compareVersions("0.2.0", "0.1.9") > 0)
        assertTrue(AppUpdater.compareVersions("0.1.0", "0.1.0") == 0)
        assertTrue(AppUpdater.compareVersions("0.0.9", "0.1.0") < 0)
        assertTrue(AppUpdater.compareVersions("1.0.0", "0.9.9") > 0)
    }

    @Test
    fun parseRelease_upToDateWhenSameOrOlder() {
        val json = """
            {"tag_name":"v0.1.0","draft":false,"prerelease":false,"assets":[]}
        """.trimIndent()
        val result = AppUpdater.parseRelease(json, "0.1.0")
        assertTrue(result is AppUpdater.Result.UpToDate)
    }

    @Test
    fun parseRelease_hasUpdateWithApkAsset() {
        val json = """
            {
              "tag_name":"v0.2.0",
              "draft":false,
              "prerelease":false,
              "body":"新版本说明",
              "assets":[
                {"name":"CodeGrid-0.2.0.apk","browser_download_url":"https://github.com/Gerbeewang/codegrid/releases/download/v0.2.0/CodeGrid-0.2.0.apk","size":12345}
              ]
            }
        """.trimIndent()
        val result = AppUpdater.parseRelease(json, "0.1.0")
        assertTrue(result is AppUpdater.Result.HasUpdate)
        val info = (result as AppUpdater.Result.HasUpdate).info
        assertEquals("0.2.0", info.version)
        assertEquals("CodeGrid-0.2.0.apk", info.apkName)
        assertEquals(12345L, info.apkSize)
    }

    @Test
    fun parseRelease_missingApkReturnsError() {
        val json = """{"tag_name":"v0.2.0","draft":false,"prerelease":false,"assets":[]}"""
        val result = AppUpdater.parseRelease(json, "0.1.0")
        assertTrue(result is AppUpdater.Result.Error)
    }
}
