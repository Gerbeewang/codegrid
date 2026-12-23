package com.codegrid.app.ui.inbound

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codegrid.app.data.Item
import com.codegrid.app.ui.AppViewModel
import com.codegrid.app.ui.scanner.BarcodeScannerPreview
import com.codegrid.app.ui.scanner.CameraPermissionGuide
import com.codegrid.app.ui.scanner.rememberCameraPermission
import kotlinx.coroutines.launch

/**
 * 入库页：进入即开启扫码预览。
 * - 老 SKU：弹出底部 BottomSheet 补货
 * - 新 SKU：跳转新建商品页
 * - 无条码商品：右上角「无条码手动建档」按钮
 */
@Composable
fun InboundScreen(
    viewModel: AppViewModel,
    onCreateNew: (String) -> Unit,
    onOpenItem: (Long) -> Unit
) {
    val permission = rememberCameraPermission()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sound by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val vibrate by viewModel.vibrateEnabled.collectAsStateWithLifecycle()

    var existingItem by remember { mutableStateOf<Item?>(null) }
    var handling by remember { mutableStateOf(false) }

    // 首次进入自动申请相机权限
    LaunchedEffect(Unit) {
        if (!permission.granted && !permission.askedOnce) {
            permission.request()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (permission.granted) {
            BarcodeScannerPreview(
                modifier = Modifier.fillMaxSize(),
                onBarcodeScanned = { raw ->
                    if (handling) return@BarcodeScannerPreview
                    val code = raw.trim()
                    if (code.isBlank()) return@BarcodeScannerPreview
                    handling = true
                    scope.launch {
                        val item = viewModel.repository.findByBarcode(code)
                        if (item != null) {
                            viewModel.feedback.success(sound, vibrate)
                            existingItem = item
                        } else {
                            viewModel.feedback.beep(sound, vibrate)
                            onCreateNew(code)
                        }
                        handling = false
                    }
                }
            )

            // 右上角：无条码手动建档
            FilledTonalButton(
                onClick = { onCreateNew("") },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Text("无条码手动建档")
            }

            // 底部操作提示
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "将条形码对准取景框，扫到后自动识别",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "老商品直接补货，新商品自动进入建档页",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        } else {
            CameraPermissionGuide(
                state = permission,
                description = "入库扫码需要相机权限"
            )
        }
    }

    existingItem?.let { item ->
        InboundRestockSheet(
            item = item,
            onDismiss = { existingItem = null },
            onConfirm = { qty ->
                scope.launch {
                    val result = viewModel.repository.changeStockById(item.id, qty)
                    existingItem = null
                    when (result) {
                        is com.codegrid.app.data.StockRepository.OpResult.Ok -> {
                            viewModel.feedback.success(sound, vibrate)
                            Toast.makeText(context, "已入库 +$qty，当前库存 ${result.item.stock}", Toast.LENGTH_SHORT).show()
                        }
                        is com.codegrid.app.data.StockRepository.OpResult.Error ->
                            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                        else -> Unit
                    }
                }
            },
            onOpenDetail = {
                existingItem = null
                onOpenItem(item.id)
            }
        )
    }
}
