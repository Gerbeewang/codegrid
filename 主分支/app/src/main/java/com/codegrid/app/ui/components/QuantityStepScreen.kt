package com.codegrid.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codegrid.app.util.ProductNameRecognizer

/**
 * 入库向导的第 3 步：选择入库数量并确认。
 *
 * 新 SKU 时展示刚拍好的封面、条码与可选名称输入框；
 * 封面图会自动做离线 OCR，尝试把商品名填进输入框（识别错了直接改）。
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
    autoRecognizeName: Boolean = true,
    onRetakePhoto: (() -> Unit)? = null,
    onConfirm: (quantity: Int, customName: String?) -> Unit
) {
    var quantityText by remember { mutableStateOf(initialQuantity.toString()) }
    var customName by remember { mutableStateOf("") }
    var recognizing by remember { mutableStateOf(false) }
    var recognizeTick by remember { mutableStateOf(0) }
    var userEditedName by remember { mutableStateOf(false) }
    val parsed = quantityText.toIntOrNull()
    val valid = parsed != null && parsed > 0
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    // 新商品建档：封面保存好后自动跑离线 OCR，猜一个商品名填进输入框。
    // 用户手动改过名称后不再覆盖；点输入框右侧「识别」可手动重试。
    LaunchedEffect(coverPath, autoRecognizeName, recognizeTick) {
        if (!autoRecognizeName || currentStock != null) return@LaunchedEffect
        val path = coverPath ?: return@LaunchedEffect
        if (recognizeTick == 0 && customName.isNotBlank()) return@LaunchedEffect
        recognizing = true
        val guessed = ProductNameRecognizer.recognizeName(context, path)
        recognizing = false
        if (guessed != null && !userEditedName) {
            customName = guessed
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AutoSizeText(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )

        CoverImage(
            coverPath = coverPath,
            contentDescription = "商品封面",
            modifier = Modifier.size(180.dp),
            corner = 20.dp
        )
        if (onRetakePhoto != null) {
            TextButton(onClick = onRetakePhoto) {
                Text("重拍封面")
            }
        } else {
            Spacer(Modifier.height(12.dp))
        }
        AutoSizeText(
            text = displayName.ifBlank {
                if (barcode.isNotBlank()) "条码 …${barcode.takeLast(4)}" else "未命名商品"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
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
                    AutoSizeText(
                        text = "$n",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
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
                onValueChange = {
                    customName = it
                    userEditedName = true
                },
                label = { Text(if (recognizing) "正在识别商品名称…" else "商品名称（选填）") },
                placeholder = {
                    Text(if (recognizing) "离线识别中" else "留空时显示条码后 4 位")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    if (recognizing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else if (coverPath != null && !recognizing) {
                        Text(
                            text = "重新识别",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .clickable {
                                    userEditedName = false
                                    recognizeTick++
                                }
                        )
                    }
                },
                supportingText = if (currentStock == null) {
                    {
                        Text(
                            if (recognizing) {
                                "已拍照，正在离线识别封面上的文字"
                            } else if (customName.isNotBlank() && !userEditedName) {
                                "根据封面文字自动识别，识别不准可直接修改"
                            } else {
                                "留空时显示条码后 4 位，可手动填写或修改"
                            }
                        )
                    }
                } else null
            )
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = {
                focusManager.clearFocus()
                parsed?.let { onConfirm(it, if (currentStock == null) customName else null) }
            },
            enabled = valid && !recognizing,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            AutoSizeText(
                text = confirmLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}
