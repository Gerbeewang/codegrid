package com.codegrid.app.update

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/**
 * 只读 ContentProvider：仅暴露 cacheDir/updates/ 下已下载的更新 APK，
 * 供系统安装器通过 content:// 读取。
 */
class UpdateApkProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val file = resolve(uri) ?: return null
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val values = arrayOfNulls<Any>(cols.size)
        cols.forEachIndexed { i, col ->
            values[i] = when (col) {
                OpenableColumns.DISPLAY_NAME -> file.name
                OpenableColumns.SIZE -> file.length()
                else -> null
            }
        }
        return MatrixCursor(cols, 1).apply { addRow(values) }
    }

    override fun getType(uri: Uri): String = MIME_APK

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("UpdateApkProvider is read-only")
        val file = resolve(uri) ?: throw FileNotFoundException("APK not found")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Read-only provider")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only provider")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("Read-only provider")

    private fun resolve(uri: Uri): File? {
        val ctx = context ?: return null
        val name = uri.lastPathSegment ?: return null
        if (!name.endsWith(".apk") || name.contains("/") || name.contains("..")) return null
        val base = UpdateInstaller.updateDir(ctx).canonicalFile
        val target = File(base, name).canonicalFile
        if (!target.path.startsWith(base.path + File.separator)) throw SecurityException("Path traversal")
        return if (target.isFile) target else null
    }

    companion object {
        const val MIME_APK = "application/vnd.android.package-archive"

        fun uriForFile(context: android.content.Context, file: File): Uri =
            Uri.Builder()
                .scheme("content")
                .authority("${context.packageName}.updateprovider")
                .appendPath(file.name)
                .build()
    }
}
