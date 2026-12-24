package com.codegrid.app.ui.item

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codegrid.app.data.Item
import com.codegrid.app.data.StockLog
import com.codegrid.app.ui.AppViewModel
import com.codegrid.app.ui.components.AutoSizeText
import com.codegrid.app.ui.components.CoverImage
import com.codegrid.app.ui.components.displayName
import com.codegrid.app.util.CoverStore
import com.codegrid.app.util.ExportUtil
import kotlinx.coroutines.launch

/**
 * 商品详情 / 编辑页：修改名称、分类备注、条码、更换封面、查看历史变动、删除商品。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
    viewModel: AppViewModel,
    itemId: Long,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val item by viewModel.repository.observeItem(itemId).collectAsStateWithLifecycle(initialValue = null)
    val logs by viewModel.repository.observeItemLogs(itemId).collectAsStateWithLifecycle(initialValue = emptyList())

    var name by remember(item?.id) { mutableStateOf(item?.name ?: "") }
    var note by remember(item?.id) { mutableStateOf(item?.note ?: "") }
    var barcode by remember(item?.id) { mutableStateOf(item?.barcode ?: "") }
    var coverPath by remember(item?.id) { mutableStateOf(item?.coverPath) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = CoverStore.saveFromUri(context, uri)
            if (saved != null) {
                coverPath?.let { CoverStore.deleteCover(it) }
                coverPath = saved
            } else {
                Toast.makeText(context, "图片处理失败", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val saved = CoverStore.saveFromBitmap(context, bitmap)
            if (saved != null) {
                coverPath?.let { CoverStore.deleteCover(it) }
                coverPath = saved
            }
        }
    }

    val current = item
    if (current == null) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("商品不存在或已删除")
            TextButton(onClick = onBack) { Text("返回") }
        }
        return
    }

    fun saveEdits() {
        val cleanBarcode = barcode.trim().takeIf { it.isNotEmpty() }
        if (cleanBarcode != null && cleanBarcode != current.barcode) {
            scope.launch {
                val existing = viewModel.repository.findByBarcode(cleanBarcode)
                if (existing != null && existing.id != current.id) {
                    Toast.makeText(context, "该条码已绑定其他商品", Toast.LENGTH_LONG).show()
                    return@launch
                }
                viewModel.repository.updateItem(
                    current.copy(
                        name = name.trim(),
                        note = note.trim(),
                        barcode = cleanBarcode,
                        coverPath = coverPath
                    )
                )
                Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
            }
        } else {
            scope.launch {
                viewModel.repository.updateItem(
                    current.copy(
                        name = name.trim(),
                        note = note.trim(),
                        barcode = cleanBarcode,
                        coverPath = coverPath
                    )
                )
                Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("商品详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "删除商品", tint = MaterialTheme.colorScheme.error)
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
                .padding(horizontal = 20.dp)
        ) {
            // 封面预览与更换
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CoverImage(
                    coverPath = coverPath,
                    contentDescription = "商品封面",
                    modifier = Modifier.size(200.dp),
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
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("重拍封面")
                }
                FilledTonalButton(
                    onClick = {
                        pickImage.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("相册选图")
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "当前库存：${current.stock}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (current.stock < viewModel.lowStockThreshold.value && current.stock <= 3)
                        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("商品名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = barcode,
                onValueChange = { barcode = it },
                label = { Text("条形码") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("分类 / 备注") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { saveEdits() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                AutoSizeText(
                    text = "保存修改",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            Spacer(Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "历史变动（${logs.size}）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { showLogs = true }) {
                    Text("查看全部")
                }
            }
            logs.take(5).forEach { log ->
                ItemLogRow(log = log)
            }
            if (logs.isEmpty()) {
                Text(
                    text = "暂无变动记录",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("删除商品？") },
            text = { Text("将同时删除「${displayName(current.name, current.barcode)}」的所有流水记录，且不可恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        scope.launch {
                            CoverStore.deleteCover(current.coverPath)
                            viewModel.repository.deleteItem(current.id)
                            onBack()
                        }
                    }
                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            }
        )
    }

    if (showLogs) {
        AlertDialog(
            onDismissRequest = { showLogs = false },
            title = { Text("历史变动") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                ) {
                    items(logs, key = { it.id }) { log ->
                        ItemLogRow(log = log)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLogs = false }) { Text("关闭") }
            }
        )
    }
}

@Composable
private fun ItemLogRow(log: StockLog) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ExportUtil.actionLabel(log.action) + "  " +
                    (if (log.delta >= 0) "+" else "") + log.delta,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = ExportUtil.formatTime(log.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "余 ${log.stockAfter}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
