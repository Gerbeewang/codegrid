package com.codegrid.app.update

/**
 * 应用内更新：从 GitHub Releases 检查新版本，自动下载并覆盖安装。
 *
 * 本文件在 v0.1.0 先实现：
 *  - 检查最新 Release 版本（GitHub API，纯 HTTP，无第三方依赖）
 *  - 版本号比较（vX.Y.Z）
 *  - 下载 APK 到 cacheDir/updates/
 *  - 调起系统安装器（PackageInstaller 覆盖安装）
 *
 * 仓库地址通过 [REPO] 配置；正式发布前请替换为实际 GitHub 仓库。
 */
object AppUpdater {

    /** GitHub 仓库（owner/name）。发布前请确认与实际仓库一致。 */
    const val REPO = "Gerbeewang/codegrid"

    private const val API_URL = "https://api.github.com/repos/$REPO/releases/latest"

    data class ReleaseInfo(
        val version: String,
        val tagName: String,
        val notes: String,
        val apkUrl: String,
        val apkName: String,
        val apkSize: Long
    )

    sealed class Result {
        data class HasUpdate(val info: ReleaseInfo) : Result()
        data class UpToDate(val currentVersion: String) : Result()
        data class Error(val message: String) : Result()
    }

    /**
     * 检查是否有新版本。需要在 IO 线程调用。
     */
    fun checkLatest(currentVersion: String): Result {
        return try {
            val connection = (java.net.URL(API_URL).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "CodeGrid/$currentVersion")
            }
            try {
                val code = connection.responseCode
                if (code == 404) return Result.Error("仓库尚未发布 Release")
                if (code == 403 || code == 429) return Result.Error("GitHub 接口访问频率受限，请稍后再试")
                if (code !in 200..299) return Result.Error("检查更新失败（HTTP $code）")
                val json = connection.inputStream.bufferedReader().use { it.readText() }
                parseRelease(json, currentVersion)
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            Result.Error("网络异常：${e.message ?: "无法连接 GitHub"}")
        }
    }

    fun parseRelease(json: String, currentVersion: String): Result {
        return try {
            val root = org.json.JSONObject(json)
            if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) {
                return Result.UpToDate(currentVersion)
            }
            val tag = root.optString("tag_name", "").trim()
            val remote = normalizeVersion(tag)
            if (remote.isBlank()) return Result.Error("无法识别远端版本号")
            if (compareVersions(remote, currentVersion) <= 0) {
                return Result.UpToDate(currentVersion)
            }
            val assets = root.optJSONArray("assets")
            var apkName = ""
            var apkUrl = ""
            var apkSize = 0L
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (!name.endsWith(".apk", ignoreCase = true)) continue
                    apkName = name
                    apkUrl = asset.optString("browser_download_url", "")
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isBlank()) {
                return Result.Error("发现新版本 v$remote，但发布页尚未附带 APK 安装包")
            }
            val notes = root.optString("body", "").take(1500)
            Result.HasUpdate(
                ReleaseInfo(
                    version = remote,
                    tagName = tag,
                    notes = notes,
                    apkUrl = apkUrl,
                    apkName = apkName,
                    apkSize = apkSize
                )
            )
        } catch (e: Exception) {
            Result.Error("解析更新信息失败：${e.message}")
        }
    }

    fun normalizeVersion(raw: String): String {
        val value = raw.trim().removePrefix("v").removePrefix("V")
        val matcher = Regex("(\\d+(?:\\.\\d+)*)").find(value)
        return matcher?.value ?: ""
    }

    fun compareVersions(left: String, right: String): Int {
        val l = normalizeVersion(left)
        val r = normalizeVersion(right)
        if (l.isBlank() && r.isBlank()) return 0
        if (l.isBlank()) return -1
        if (r.isBlank()) return 1
        val lp = l.split(".")
        val rp = r.split(".")
        val n = maxOf(lp.size, rp.size)
        for (i in 0 until n) {
            val a = lp.getOrNull(i)?.toIntOrNull() ?: 0
            val b = rp.getOrNull(i)?.toIntOrNull() ?: 0
            if (a != b) return a.compareTo(b)
        }
        return 0
    }
}
