package com.codegrid.app.ui.inbound

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codegrid.app.data.StockRepository
import com.codegrid.app.ui.AppViewModel
import com.codegrid.app.ui.components.CoverImage
import com.codegrid.app.util.CoverStore
import kotlinx.coroutines.launch

/**
 * 新建商品页：从入库扫码（新条码）或「无条码手动建档」进入。
 * 上方显著引导拍摄封面照片（支持相册选图），下方填写初始数量、名称、备注与条码。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewItemScreen(
    viewModel: AppViewModel,
    initialBarcode: String?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var barcode by remember { mutableStateOf(initialBarcode.orEmpty()) }
    var name by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var stockText by remember { mutableStateOf("1") }
    var coverPath by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    // 相册选图（Photo Picker，无需存储权限）
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = CoverStore.saveFromUri(context, uri)
            if (saved != null) {
                coverPath?.let { CoverStore.deleteCover(it) }
                coverPath = saved
            } else {
                Toast.makeText(context, "图片处理失败，请换一张", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 系统相机拍照（可用时优先；无相机时提示用相册）
    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val saved = CoverStore.saveFromBitmap(context, bitmap)
            if (saved != null) {
                coverPath?.let { CoverStore.deleteCover(it) }
                coverPath = saved
            } else {
                Toast.makeText(context, "照片保存失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun save() {
        if (saving) return
        val initialStock = stockText.toIntOrNull() ?: 0
        val cleanBarcode = barcode.trim().takeIf { it.isNotEmpty() }
        // 校验条码唯一性
        scope.launch {
            saving = true
            try {
                if (cleanBarcode != null) {
                    val existing = viewModel.repository.findByBarcode(cleanBarcode)
                    if (existing != null) {
                        Toast.makeText(context, "该条码已存在，请直接入库补货", Toast.LENGTH_LONG).show()
                        return@launch
                    }
                }
                viewModel.repository.createItem(
                    barcode = cleanBarcode,
                    name = name,
                    note = note,
                    coverPath = coverPath,
                    initialStock = initialStock.coerceAtLeast(0)
                )
                Toast.makeText(context, "已保存商品", Toast.LENGTH_SHORT).show()
                onBack()
            } catch (e: Exception) {
                Toast.makeText(context, "保存失败：${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                saving = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("新建商品") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // 封面引导
            Text(
                text = "拍一张封面照片",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "封面用于货架快速辨认，建议拍清晰的正视图",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CoverImage(
                    coverPath = coverPath,
                    contentDescription = "商品封面",
                    modifier = Modifier.size(180.dp),
                    corner = 20.dp
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = { takePicture.launch(null) },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("拍照")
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

            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = stockText,
                onValueChange = { input ->
                    if (input.all { it.isDigit() } && input.length <= 7) stockText = input
                },
                label = { Text("初始库存数量") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("商品名称（选填）") },
                placeholder = { Text("留空时显示条码后 4 位") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = barcode,
                onValueChange = { barcode = it },
                label = { Text("条形码（无条码可留空）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("分类 / 备注（选填）") },
                singleLine = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { save() },
                enabled = !saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("保存商品", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
