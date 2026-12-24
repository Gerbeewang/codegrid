package com.codegrid.app.ui.outbound

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.codegrid.app.data.Item
import com.codegrid.app.data.StockRepository
import com.codegrid.app.ui.AppViewModel
import com.codegrid.app.ui.components.CoverImage
import com.codegrid.app.ui.components.displayName
import com.codegrid.app.ui.scanner.BarcodeScannerPreview
import com.codegrid.app.ui.scanner.CameraPermissionGuide
import com.codegrid.app.ui.scanner.rememberCameraPermission

/**
 * 出库页（全屏）：进入即连续扫码核销。
 * - 有库存：自动 -1，写入出库流水，底部浮条提示；若扣完库存归零，商品自动从货架移除
 * - 库存为 0：错误震动 + 弹窗（强行扣减 / 前往补货 / 取消）
 * - 不存在：错误震动 + 提示
 * 同一条码 1.8 秒防抖，避免一秒内误扣多次。
 */
@Composable
fun OutboundScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit = {},
    onGoInbound: () -> Unit = {}
) {
    val permission = rememberCameraPermission()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sound by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val vibrate by viewModel.vibrateEnabled.collectAsStateWithLifecycle()

    var lastBarcode by remember { mutableStateOf("") }
    var lastScannedAt by remember { mutableStateOf(0L) }
    var busy by remember { mutableStateOf(false) }
    var bannerItem by remember { mutableStateOf<Item?>(null) }
    var bannerStock by remember { mutableStateOf(0) }
    var bannerRemoved by remember { mutableStateOf(false) }
    var zeroStockItem by remember { mutableStateOf<Item?>(null) }

    LaunchedEffect(Unit) {
        if (!permission.granted && !permission.askedOnce) permission.request()
    }

    // 浮条自动消失
    LaunchedEffect(bannerItem) {
        if (bannerItem != null) {
            delay(1800)
            bannerItem = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (permission.granted) {
            BarcodeScannerPreview(
                modifier = Modifier.fillMaxSize(),
                onBarcodeScanned = { raw ->
                    val code = raw.trim()
                    if (code.isNotBlank() && !busy) {
                        val now = System.currentTimeMillis()
                        val debounced = code == lastBarcode && now - lastScannedAt < 1800L
                        if (!debounced) {
                            lastBarcode = code
                            lastScannedAt = now
                            busy = true
                            scope.launch {
                                try {
                                    val item = viewModel.repository.findByBarcode(code)
                                    when {
                                        item == null -> {
                                            viewModel.feedback.error(sound, vibrate)
                                            Toast.makeText(context, "未找到该条码商品", Toast.LENGTH_SHORT).show()
                                        }
                                        item.stock <= 0 -> {
                                            viewModel.feedback.error(sound, vibrate)
                                            zeroStockItem = item
                                        }
                                        else -> {
                                            val result = viewModel.repository.changeStockByBarcode(code, -1)
                                            if (result is StockRepository.OpResult.Ok) {
                                                viewModel.feedback.beep(sound, vibrate)
                                                bannerItem = result.item
                                                bannerStock = result.item.stock
                                                bannerRemoved = result.item.stock <= 0
                                                lastScannedAt = System.currentTimeMillis()
                                            }
                                        }
                                    }
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    }
                }
            )

            // 顶部返回 + 标题
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.45f),
                    contentColor = Color.White
                ) {
                    Text(
                        text = "连续扫码出库模式",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // 底部醒目浮条
            bannerItem?.let { item ->
                OutboundBanner(
                    item = item,
                    stock = bannerStock,
                    removed = bannerRemoved,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                )
            }
        } else {
            CameraPermissionGuide(
                state = permission,
                description = "出库扫码需要相机权限"
            )
            Box(modifier = Modifier.padding(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
                }
            }
        }
    }

    // 库存为 0 弹窗
    zeroStockItem?.let { item ->
        AlertDialog(
            onDismissRequest = { zeroStockItem = null },
            title = { Text("库存已为 0") },
            text = {
                Text("「${displayName(item.name, item.barcode)}」当前库存为 0。是否仍要强行扣减，或前往补货？")
            },
            confirmButton = {
                TextButton(onClick = {
                    zeroStockItem = null
                    scope.launch {
                        val result = viewModel.repository.forceOutById(item.id)
                        if (result is StockRepository.OpResult.Ok) {
                            viewModel.feedback.beep(sound, vibrate)
                            bannerItem = result.item
                            bannerStock = result.item.stock
                            bannerRemoved = result.item.stock <= 0
                            lastScannedAt = System.currentTimeMillis()
                        } else if (result is StockRepository.OpResult.Error) {
                            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("强行扣减") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        zeroStockItem = null
                        onGoInbound()
                    }) { Text("前往补货") }
                    TextButton(onClick = { zeroStockItem = null }) { Text("取消") }
                }
            }
        )
    }
}

@Composable
private fun OutboundBanner(
    item: Item,
    stock: Int,
    removed: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverImage(
                coverPath = item.coverPath,
                contentDescription = item.name,
                modifier = Modifier.size(52.dp),
                corner = 10.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName(item.name, item.barcode),
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (removed) {
                        "库存 -1（已归零，商品已从货架移除）"
                    } else {
                        "库存 -1（剩余：$stock）"
                    },
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                    fontSize = 14.sp
                )
            }
        }
    }
}
