package com.codegrid.app.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * 单行 / 多行自适应文字：在可用宽度内自动缩小字号，避免出现不协调的换行或截断。
 *
 * 适用于按钮文字、标签、标题等「应当一行放下」的场景：先按原始字号测量，
 * 放不下时二分查找能放下的最大字号（最小到 [minFontSize]），仍放不下才省略号。
 * 纯 Compose 1.7 实现，不依赖 1.8 的 TextAutoSize。
 */
@Composable
fun AutoSizeText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
    minFontSize: TextUnit = 9.sp,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    /**
     * 用于测量宽度的参考文字。同一行里多个控件传入同一段最长文字时，
     * 它们会缩小到相同的字号，避免同一组按钮字号大小不一。
     */
    sizeReferenceText: String? = null
) {
    val merged = remember(style, color, fontWeight, textAlign) {
        style.copy(
            color = if (color == Color.Unspecified) style.color else color,
            fontWeight = fontWeight ?: style.fontWeight,
            textAlign = textAlign ?: style.textAlign
        )
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val baseFont = merged.fontSize.takeIf { it.isSp && it.value > 0f } ?: 16.sp
    val minFont = if (minFontSize.value > baseFont.value) baseFont else minFontSize

    BoxWithConstraints(modifier = modifier) {
        val maxWidthPx = constraints.maxWidth
        val maxHeightPx = if (maxLines > 1) constraints.maxHeight else Constraints.Infinity
        val lineHeightMultiplier = merged.lineHeight.takeIf { it.isSp && it.value > 0f }
            ?.let { it.value / baseFont.value } ?: 1.3f

        val fitText = sizeReferenceText?.takeIf { it.isNotEmpty() } ?: text
        val chosen = remember(text, fitText, merged, maxWidthPx, maxHeightPx, baseFont, minFont) {
            if (maxWidthPx <= 0) return@remember baseFont

            fun fits(size: Float): Boolean {
                val heightPx = (size * lineHeightMultiplier * maxLines).toInt()
                if (maxHeightPx != Constraints.Infinity && heightPx > maxHeightPx) return false
                val constraints = Constraints(
                    maxWidth = maxWidthPx,
                    maxHeight = if (maxHeightPx == Constraints.Infinity) Constraints.Infinity else maxHeightPx
                )
                val layout = measurer.measure(
                    text = fitText,
                    style = merged.copy(fontSize = size.sp, lineHeight = TextUnit.Unspecified),
                    maxLines = maxLines,
                    softWrap = maxLines > 1,
                    overflow = TextOverflow.Clip,
                    constraints = constraints
                )
                return if (maxLines == 1) {
                    !layout.hasVisualOverflow && layout.lineCount <= 1
                } else {
                    !layout.hasVisualOverflow && layout.lineCount <= maxLines
                }
            }

            val maxPx = with(density) { baseFont.toPx() }
            val minPx = with(density) { minFont.toPx() }
            if (fits(maxPx)) return@remember baseFont

            var low = minPx
            var high = maxPx
            var best = minPx
            var found = false
            repeat(10) {
                val mid = (low + high) / 2f
                if (fits(mid)) {
                    best = mid
                    found = true
                    low = mid
                } else {
                    high = mid
                }
            }
            if (!found) minFont else with(density) { best.toSp() }
        }

        Text(
            text = text,
            style = merged.copy(fontSize = chosen),
            maxLines = maxLines,
            softWrap = maxLines > 1,
            overflow = overflow,
            textAlign = textAlign
        )
    }
}
