package com.codegrid.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 入库向导的第 3 步：选择入库数量并确认。
 *
 * 新 SKU 时展示刚拍好的封面、条码与可选名称输入框；
 * 老 SKU 补货时展示已有封面、名称与当前库存。
 */
@Composable
fun QuantityStepScreen(
    title: String,
    subtitle: String,
    coverPath: String?,
    displayName: String,
    barcode: String,
    currentStock: Int?,
    initialQuantity: Int,
    confirmLabel: String,
    onConfirm: (quantity: Int, customName: String?) -> Unit
) {
    var quantityText by remember { mutableStateOf(initialQuantity.toString()) }
    var customName by remember { mutableStateOf("") }
    val parsed = quantityText.toIntOrNull()
    val valid = parsed != null && parsed > 0
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )

        CoverImage(
            coverPath = coverPath,
            contentDescription = "商品封面",
            modifier = Modifier.size(180.dp),
            corner = 20.dp
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = displayName.ifBlank {
                if (barcode.isNotBlank()) "条码 …${barcode.takeLast(4)}" else "未命名商品"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (barcode.isNotBlank()) {
            Text(
                text = barcode,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (currentStock != null) {
            Text(
                text = "当前库存：$currentStock",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(1, 5, 10).forEach { n ->
                FilledTonalButton(
                    onClick = { quantityText = n.toString() },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("$n", fontSize = 16.sp)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = quantityText,
            onValueChange = { input ->
                if (input.all { it.isDigit() } && input.length <= 7) quantityText = input
            },
            label = { Text("入库数量") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        if (currentStock == null) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = customName,
                onValueChange = { customName = it },
                label = { Text("商品名称（选填）") },
                placeholder = { Text("留空时显示条码后 4 位") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = {
                focusManager.clearFocus()
                parsed?.let { onConfirm(it, if (currentStock == null) customName else null) }
            },
            enabled = valid,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(confirmLabel, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
