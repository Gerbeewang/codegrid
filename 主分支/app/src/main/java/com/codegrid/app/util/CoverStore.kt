package com.codegrid.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * 封面图本地存储与压缩工具。
 *
 * 所有封面图片都存放在 App 私有目录 `filesDir/covers/` 下，
 * 保存前统一缩放到最大宽度 [MAX_WIDTH] 并以 JPEG 质量 [JPEG_QUALITY] 压缩，
 * 保证上百个 SKU 时仍能流畅加载且节省空间。
 */
object CoverStore {

    private const val COVER_DIR = "covers"
    const val MAX_WIDTH = 720
    const val JPEG_QUALITY = 80

    fun coverDir(context: Context): File =
        File(context.filesDir, COVER_DIR).apply { if (!exists()) mkdirs() }

    /**
     * 从 Uri 读取图片，执行 EXIF 旋转校正、缩放与压缩后保存到私有目录。
     * 新文件名使用时间戳 + 随机数生成，避免覆盖。
     *
     * @return 新封面的绝对路径；失败返回 null
     */
    fun saveFromUri(context: Context, uri: Uri): String? {
        return try {
            val resolver = context.contentResolver
            // 先读取 EXIF 方向（部分相册照片会带旋转标记）。
            val orientation = resolver.openInputStream(uri)?.use { input ->
                try {
                    ExifInterface(input).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } catch (_: Exception) {
                    ExifInterface.ORIENTATION_NORMAL
                }
            } ?: ExifInterface.ORIENTATION_NORMAL

            // 两遍解码：先只读尺寸计算 inSampleSize，再解码实际 bitmap。
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight)
            }
            val decoded = resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            } ?: return null

            val oriented = applyOrientation(decoded, orientation)
            val scaled = scaleToMaxWidth(oriented)
            saveBitmap(context, scaled)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 直接把已有 Bitmap 保存为压缩后的封面（供 CameraX 拍照回调使用）。
     */
    fun saveFromBitmap(context: Context, bitmap: Bitmap): String? {
        return try {
            val scaled = scaleToMaxWidth(bitmap)
            saveBitmap(context, scaled)
        } catch (_: Exception) {
            null
        }
    }

    private fun saveBitmap(context: Context, bitmap: Bitmap): String {
        val file = File(coverDir(context), "cover_${System.currentTimeMillis()}_${(1000..9999).random()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.flush()
        }
        return file.absolutePath
    }

    private fun calculateInSampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (width / sample > MAX_WIDTH * 2 && height / sample > MAX_WIDTH * 2) {
            sample *= 2
        }
        return sample
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun scaleToMaxWidth(bitmap: Bitmap): Bitmap {
        if (bitmap.width <= MAX_WIDTH) return bitmap
        val ratio = MAX_WIDTH.toFloat() / bitmap.width
        val targetHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, MAX_WIDTH, targetHeight, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    /** 删除封面文件（更换封面或删除商品时调用，忽略失败）。 */
    fun deleteCover(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            if (file.isFile) file.delete()
        } catch (_: Exception) {
        }
    }

    /** 仅读取流用于测试或压缩校验。 */
    fun decodeStream(stream: InputStream): Bitmap? = BitmapFactory.decodeStream(stream)
}
