package com.codegrid.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import coil.compose.AsyncImage
import java.io.File

/**
 * 商品封面图。未拍照或文件不存在时显示简洁的默认占位图。
 */
@Composable
fun CoverImage(
    coverPath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val file = coverPath?.let { File(it) }
        if (file != null && file.exists()) {
            AsyncImage(
                model = file,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(36.dp)
            )
        }
    }
}

/**
 * 商品显示名称：未命名时回退为条码后 4 位，再不行显示「未命名商品」。
 */
fun displayName(name: String, barcode: String?): String {
    if (name.isNotBlank()) return name
    if (!barcode.isNullOrBlank()) {
        val tail = barcode.takeLast(4)
        return if (tail.isNotBlank()) "条码 …$tail" else "未命名商品"
    }
    return "未命名商品"
}
