package com.codegrid.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 库存数量角标。低库存时标红提醒。
 */
@Composable
fun StockBadge(
    stock: Int,
    lowStock: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = when {
        lowStock -> MaterialTheme.colorScheme.error
        stock <= 0 -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.primary
    }
    val fg = when {
        lowStock || stock <= 0 -> MaterialTheme.colorScheme.onError
        else -> MaterialTheme.colorScheme.onPrimary
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg,
        contentColor = if (stock <= 0 && !lowStock) Color.White else fg
    ) {
        Text(
            text = stock.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}
