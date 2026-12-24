package com.codegrid.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

/**
 * 离线 OCR 商品名称识别：对刚拍好的封面图做中文 + 英文文字识别，
 * 再用 [ProductNameGuesser] 从识别结果里猜一个最像商品名的文本。
 *
 * 全部在本机完成（ML Kit bundled 模型，不联网、不申请额外权限）。
 * 任何失败都返回 null，由调用方兜底为手动输入。
 */
object ProductNameRecognizer {

    /**
     * 识别本地图片文件中的商品名。
     *
     * @param coverPath [CoverStore] 返回的本地封面路径
     * @return 猜测的名称；识别失败或无合适文本返回 null
     */
    suspend fun recognizeName(context: Context, coverPath: String): String? {
        val bitmap = decodeScaled(coverPath) ?: return null
        return try {
            recognizeName(bitmap)
        } catch (_: Exception) {
            null
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    /** 识别 [Bitmap] 中的商品名（不负责回收 bitmap）。 */
    suspend fun recognizeName(bitmap: Bitmap): String? {
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        return try {
            val text = suspendCancellableCoroutine<com.google.mlkit.vision.text.Text?> { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
            val lines = text?.textBlocks
                ?.flatMap { block -> block.lines.map { it.text } }
                .orEmpty()
            ProductNameGuesser.guess(lines)?.takeIf { it.isNotBlank() }
        } finally {
            recognizer.close()
        }
    }

    /** 解码图片并限制最长边 1600px，避免大图占用过多内存、拖慢识别。 */
    private fun decodeScaled(path: String): Bitmap? {
        val file = File(path)
        if (!file.isFile) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            val maxEdge = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxEdge / sample > 1600) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(path, options)
        } catch (_: Exception) {
            null
        }
    }
}
