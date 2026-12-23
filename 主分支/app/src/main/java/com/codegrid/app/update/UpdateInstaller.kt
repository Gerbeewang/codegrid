package com.codegrid.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 更新安装器：下载 APK、调用 PackageInstaller 覆盖安装。
 */
object UpdateInstaller {

    /** 下载目录：cacheDir/updates */
    fun updateDir(context: Context): File =
        File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }

    /**
     * 下载 APK 到私有目录。必须在 IO 线程调用。
     * @param onProgress 已下载字节数 / 总字节数（total 可能为 -1）
     */
    fun downloadApk(
        context: Context,
        info: AppUpdater.ReleaseInfo,
        onProgress: (Long, Long) -> Unit
    ): File {
        val dir = updateDir(context)
        // 清理旧包，避免残留
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, safeName(info.apkName.ifBlank { "codegrid-${info.version}.apk" }))

        val connection = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "CodeGrid-Update")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("下载失败（HTTP $code）")
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, total)
                    }
                    output.flush()
                }
            }
        } finally {
            connection.disconnect()
        }
        return target
    }

    /** 是否已允许「安装未知来源应用」。 */
    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    /** 打开系统的「允许安装未知应用」设置页。 */
    fun openInstallPermissionSettings(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    /** 调起系统安装器（覆盖安装同包名旧版本）。 */
    fun installApk(context: Context, apk: File) {
        val uri = UpdateApkProvider.uriForFile(context, apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, UpdateApkProvider.MIME_APK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun safeName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
}
