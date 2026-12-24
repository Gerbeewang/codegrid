package com.codegrid.app.ui.inbound

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codegrid.app.data.Item
import com.codegrid.app.data.StockRepository
import com.codegrid.app.ui.AppViewModel
import com.codegrid.app.ui.components.QuantityStepScreen
import com.codegrid.app.ui.components.displayName
import com.codegrid.app.ui.scanner.BarcodeScannerPreview
import com.codegrid.app.ui.scanner.CameraPermissionGuide
import com.codegrid.app.ui.scanner.rememberCameraPermission
import com.codegrid.app.ui.scanner.rememberCameraScannerController
import com.codegrid.app.util.CoverStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 入库向导（全屏）：进入即扫码 → 自动调用相机拍照 → 选择数量 → 确认入库。
 *
 * - 扫到新条码：自动拍照（可重拍 / 相册选图）→ 数量 + 名称 → 新建商品并入库
 * - 扫到老条码：自动拍照（可跳过，沿用原封面）→ 数量 → 补货
 * - 无条码商品：点「无条码？手动输入」进入手动流程（条码可留空）
 * - 每一步都可返回上一步，重新扫码 / 重拍
 */
private enum class InboundStep { SCAN, PHOTO, QUANTITY }

@Composable
fun InboundFlowScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permission = rememberCameraPermission()
    val cameraController = rememberCameraScannerController()
    val sound by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val vibrate by viewModel.vibrateEnabled.collectAsStateWithLifecycle()

    var step by remember { mutableStateOf(InboundStep.SCAN) }
    var barcode by remember { mutableStateOf("") }
    var existingItem by remember { mutableStateOf<Item?>(null) }
    var coverPath by remember { mutableStateOf<String?>(null) }
    var scanningLocked by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var manualBarcode by remember { mutableStateOf("") }
    var photoTick by remember { mutableStateOf(0) }

    // 首次进入自动申请相机权限
    LaunchedEffect(Unit) {
        if (!permission.granted && !permission.askedOnce) permission.request()
    }

    // 收到相机回调的 Bitmap 后压缩保存为封面并进入数量步骤
    fun onPhotoCaptured(bitmap: android.graphics.Bitmap?) {
        if (bitmap == null) {
            Toast.makeText(context, "拍照失败，请重试", Toast.LENGTH_SHORT).show()
            return
        }
        val saved = CoverStore.saveFromBitmap(context, bitmap)
        if (saved == null) {
            Toast.makeText(context, "照片保存失败", Toast.LENGTH_SHORT).show()
            return
        }
        coverPath?.let { CoverStore.deleteCover(it) }
        coverPath = saved
        step = InboundStep.QUANTITY
    }

    // 相册选图（拍照步骤的备选）
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = CoverStore.saveFromUri(context, uri)
            if (saved != null) {
                coverPath?.let { CoverStore.deleteCover(it) }
                coverPath = saved
                step = InboundStep.QUANTITY
            } else {
                Toast.makeText(context, "图片处理失败，请换一张", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun handleBarcode(code: String) {
        val clean = code.trim()
        if (clean.isEmpty() || scanningLocked) return
        scanningLocked = true
        scope.launch {
            // 已归档（库存归零自动移除）的商品也按老商品处理，补货后自动恢复上架
            val item = viewModel.repository.findAnyByBarcode(clean)
            if (item != null) {
                viewModel.feedback.success(sound, vibrate)
                existingItem = item
            } else {
                viewModel.feedback.beep(sound, vibrate)
                existingItem = null
            }
            barcode = clean
            coverPath = null
            photoTick = 0
            step = InboundStep.PHOTO
            scanningLocked = false
        }
    }

    // 进入拍照步骤：等相机管线就绪后自动拍一张
    LaunchedEffect(step, photoTick) {
        if (step == InboundStep.PHOTO && permission.granted) {
            cameraController.onCaptured = { bitmap -> onPhotoCaptured(bitmap) }
            // 等预览与 ImageCapture 绑定完成
            delay(700)
            if (step == InboundStep.PHOTO) {
                cameraController.capture()
            }
        }
    }

    fun confirmQuantity(quantity: Int, customName: String?) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val item = existingItem
                if (item != null) {
                    val result = viewModel.repository.changeStockById(item.id, quantity)
                    when (result) {
                        is StockRepository.OpResult.Ok -> {
                            viewModel.feedback.success(sound, vibrate)
                            Toast.makeText(
                                context,
                                "已入库 +$quantity，当前库存 ${result.item.stock}",
                                Toast.LENGTH_SHORT
                            ).show()
                            onFinished()
                        }
                        is StockRepository.OpResult.Error ->
                            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                        else -> Unit
                    }
                } else {
                    viewModel.repository.createItem(
                        barcode = barcode.ifBlank { null },
                        name = customName.orEmpty(),
                        note = "",
                        coverPath = coverPath,
                        initialStock = quantity
                    )
                    viewModel.feedback.success(sound, vibrate)
                    Toast.makeText(context, "已入库 $quantity 件", Toast.LENGTH_SHORT).show()
                    onFinished()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "保存失败：${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                busy = false
            }
        }
    }

    when (step) {
        // ---------- 第 1 步：扫码 ----------
        InboundStep.SCAN -> {
            Box(modifier = Modifier.fillMaxSize()) {
                if (permission.granted) {
                    BarcodeScannerPreview(
                        modifier = Modifier.fillMaxSize(),
                        scanning = true,
                        onBarcodeScanned = { handleBarcode(it) }
                    )
                } else {
                    CameraPermissionGuide(state = permission, description = "入库扫码需要相机权限")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
                    }
                    Text(
                        text = "入库 · 扫码",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "将条形码对准取景框，扫到后自动进入拍照",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    TextButton(onClick = {
                        manualBarcode = ""
                        showManualDialog = true
                    }) {
                        Text("无条码？手动输入", color = Color.White)
                    }
                }
            }

            if (showManualDialog) {
                AlertDialog(
                    onDismissRequest = { showManualDialog = false },
                    title = { Text("手动输入条码") },
                    text = {
                        Column {
                            Text(
                                text = "无条码商品可直接留空，或输入自定义条码/编号",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = manualBarcode,
                                onValueChange = { manualBarcode = it },
                                label = { Text("条码 / 编号（可留空）") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showManualDialog = false
                            val manualCode = manualBarcode.trim()
                            scope.launch {
                                // 手动输入条码也可能命中已有或已归档商品
                                val item = if (manualCode.isEmpty()) null
                                    else viewModel.repository.findAnyByBarcode(manualCode)
                                existingItem = item
                                barcode = manualCode
                                coverPath = null
                                photoTick = 0
                                step = InboundStep.PHOTO
                            }
                        }) { Text("下一步") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showManualDialog = false }) { Text("取消") }
                    }
                )
            }
        }

        // ---------- 第 2 步：自动拍照 ----------
        InboundStep.PHOTO -> {
            Box(modifier = Modifier.fillMaxSize()) {
                if (permission.granted) {
                    BarcodeScannerPreview(
                        modifier = Modifier.fillMaxSize(),
                        controller = cameraController,
                        scanning = false,
                        onBarcodeScanned = {}
                    )
                } else {
                    CameraPermissionGuide(state = permission, description = "入库拍照需要相机权限")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        step = InboundStep.SCAN
                    }) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "重新扫码", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "入库 · 拍封面",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (barcode.isBlank()) "无条码商品" else barcode,
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (existingItem != null)
                            "自动拍照中…可重拍或沿用原封面"
                        else
                            "自动拍照中…可重拍或从相册选择",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                photoTick++
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("重拍")
                        }
                        FilledTonalButton(
                            onClick = {
                                pickImage.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("相册选图")
                        }
                    }
                    if (existingItem != null) {
                        TextButton(onClick = { step = InboundStep.QUANTITY }) {
                            Text("沿用原封面，下一步", color = Color.White)
                        }
                    }
                }
            }
        }

        // ---------- 第 3 步：数量 + 确认 ----------
        InboundStep.QUANTITY -> {
            val item = existingItem
            QuantityStepScreen(
                title = if (item != null) "补货入库" else "新建商品入库",
                subtitle = if (item != null) "老商品补货，确认入库数量" else "新商品建档，确认初始入库数量",
                coverPath = coverPath ?: item?.coverPath,
                displayName = item?.let { displayName(it.name, it.barcode) }.orEmpty(),
                barcode = barcode,
                currentStock = item?.stock,
                initialQuantity = 1,
                confirmLabel = "确认入库",
                onConfirm = { quantity, customName -> confirmQuantity(quantity, customName) }
            )
        }
    }
}
