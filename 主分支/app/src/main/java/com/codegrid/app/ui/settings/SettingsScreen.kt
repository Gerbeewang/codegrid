package com.codegrid.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codegrid.app.ui.theme.LocalIsGlassTheme
import com.codegrid.app.ui.theme.glassBorder
import com.codegrid.app.settings.AppSettings
import com.codegrid.app.settings.ThemeMode
import com.codegrid.app.ui.AppViewModel
import com.codegrid.app.ui.components.AutoSizeText
import com.codegrid.app.update.AppUpdater
import com.codegrid.app.update.UpdateInstaller
import com.codegrid.app.util.BackupUtil
import com.codegrid.app.util.ExportUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 设置页：流水入口、低库存阈值、声音/震动开关、数据导出备份、检查更新、请作者喝咖啡。
 */
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onOpenLogs: () -> Unit,
    onOpenSupport: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val threshold by viewModel.lowStockThreshold.collectAsStateWithLifecycle()
    val sound by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val vibrate by viewModel.vibrateEnabled.collectAsStateWithLifecycle()
    val gridColumns by viewModel.gridColumns.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val glassTransparency by viewModel.glassTransparency.collectAsStateWithLifecycle()

    var showThresholdDialog by remember { mutableStateOf(false) }
    var messageDialog by remember { mutableStateOf<String?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var pendingRelease by remember { mutableStateOf<AppUpdater.ReleaseInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    // 导出：使用系统「另存为」文档选择器，用户自己选择保存位置，无需存储权限。
    // CreateDocument 的 mime 在注册时固定，这里统一用 */*，文件名决定保存类型（.csv / .zip）。
    var exportFileName by remember { mutableStateOf("") }
    var exportWriter by remember { mutableStateOf<((java.io.OutputStream) -> Unit)?>(null) }
    var exportingBackup by remember { mutableStateOf(false) }
    var importingBackup by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val writer = exportWriter
        val fileName = exportFileName
        exportWriter = null
        exportFileName = ""
        if (uri != null && writer != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out -> writer(out) }
                    }
                    Toast.makeText(context, "已导出 $fileName", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "导出失败：${e.message}", Toast.LENGTH_LONG).show()
                } finally {
                    exportingBackup = false
                }
            }
        } else {
            exportingBackup = false
        }
    }

    fun startExport(fileName: String, writer: (java.io.OutputStream) -> Unit) {
        exportFileName = fileName
        exportWriter = writer
        try {
            exportLauncher.launch(fileName)
        } catch (e: Exception) {
            exportWriter = null
            exportingBackup = false
            Toast.makeText(context, "无法启动保存：${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    // 导入：系统文件选择器选码格导出的 .zip 备份包（不申请存储权限）
    var pendingImport by remember { mutableStateOf<BackupUtil.ImportResult?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                importingBackup = true
                val result = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            BackupUtil.importBackup(context, input)
                        } ?: BackupUtil.ImportResult(false, emptyList(), emptyList(), 0, "无法读取所选文件")
                    } catch (e: Exception) {
                        BackupUtil.ImportResult(false, emptyList(), emptyList(), 0, "读取失败：${e.message}")
                    }
                }
                importingBackup = false
                if (result.ok) pendingImport = result else messageDialog = result.error ?: "导入失败"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "设置",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // 流水记录
        SettingsCard {
            SettingsRow(
                icon = { Icon(Icons.Rounded.History, contentDescription = null) },
                title = "出入库流水",
                subtitle = "查看全部操作记录，支持撤销",
                onClick = onOpenLogs
            )
        }

        Spacer(Modifier.height(12.dp))

        // 外观
        SettingsCard {
            AppearanceSection(
                themeMode = themeMode,
                glassTransparency = glassTransparency,
                onSelectMode = { mode ->
                    scope.launch { viewModel.settings.setThemeMode(mode) }
                },
                onTransparencyChange = { value ->
                    scope.launch { viewModel.settings.setGlassTransparency(value) }
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        // 库存与显示
        SettingsCard {
            SettingsRow(
                icon = null,
                title = "低库存预警阈值",
                subtitle = "低于该数量时货架标红（当前 $threshold）",
                onClick = { showThresholdDialog = true }
            )
            SettingsRow(
                icon = null,
                title = "货架每行卡片数",
                subtitle = "当前 $gridColumns 列",
                onClick = {
                    scope.launch {
                        viewModel.settings.setGridColumns(if (gridColumns == 2) 3 else 2)
                    }
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        // 反馈开关
        SettingsCard {
            SettingsSwitchRow(
                title = "扫码声音提示",
                subtitle = "扫码成功 / 失败时播放提示音",
                checked = sound,
                onCheckedChange = { scope.launch { viewModel.settings.setSoundEnabled(it) } }
            )
            SettingsSwitchRow(
                title = "震动反馈",
                subtitle = "扫码成功 / 失败时震动",
                checked = vibrate,
                onCheckedChange = { scope.launch { viewModel.settings.setVibrateEnabled(it) } }
            )
        }

        Spacer(Modifier.height(12.dp))

        // 导出与备份
        SettingsCard {
            SettingsRow(
                icon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                title = "导出商品 CSV",
                subtitle = "导出当前全部商品为表格（Excel/WPS 可打开）",
                onClick = {
                    scope.launch {
                        val items = viewModel.repository.getAllItemsOnce()
                        startExport("codegrid_items.csv") { out ->
                            out.write(ExportUtil.itemsToCsv(items).toByteArray(Charsets.UTF_8))
                        }
                    }
                }
            )
            SettingsRow(
                icon = null,
                title = "导出流水 CSV",
                subtitle = "导出全部出入库流水为表格",
                onClick = {
                    scope.launch {
                        val logs = viewModel.repository.getAllLogsOnce()
                        startExport("codegrid_logs.csv") { out ->
                            out.write(ExportUtil.logsToCsv(logs).toByteArray(Charsets.UTF_8))
                        }
                    }
                }
            )
            SettingsRow(
                icon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                title = if (exportingBackup) "正在打包备份…" else "导出完整备份（含照片 ZIP）",
                subtitle = "商品 + 流水 + 封面照片打成一个压缩包，换手机迁移用",
                onClick = {
                    if (exportingBackup) return@SettingsRow
                    exportingBackup = true
                    val name = BackupUtil.suggestedFileName()
                    scope.launch {
                        val items = viewModel.repository.getAllItemsOnce()
                        val logs = viewModel.repository.getAllLogsOnce()
                        // 先在缓存目录打好 ZIP，再交给系统保存器写出去
                        try {
                            val tmp = withContext(Dispatchers.IO) {
                                val file = java.io.File(context.cacheDir, "backup_export.zip")
                                file.outputStream().use { out ->
                                    BackupUtil.exportBackup(context, items, logs, out)
                                }
                                file
                            }
                            startExport(name) { out ->
                                tmp.inputStream().use { input -> input.copyTo(out) }
                                tmp.delete()
                            }
                        } catch (e: Exception) {
                            exportingBackup = false
                            messageDialog = "打包备份失败：${e.message}"
                        }
                    }
                }
            )
            SettingsRow(
                icon = { Icon(Icons.Rounded.Upload, contentDescription = null) },
                title = if (importingBackup) "正在导入…" else "导入备份（ZIP）",
                subtitle = "选择之前导出的备份压缩包，恢复商品、流水与照片",
                onClick = {
                    if (importingBackup) return@SettingsRow
                    try {
                        importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    } catch (e: Exception) {
                        Toast.makeText(context, "无法打开文件选择器：${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            )
            SettingsRow(
                icon = null,
                title = "导出完整备份 JSON（不含照片）",
                subtitle = "仅商品 + 流水文本数据，适合排查问题",
                onClick = {
                    scope.launch {
                        val items = viewModel.repository.getAllItemsOnce()
                        val logs = viewModel.repository.getAllLogsOnce()
                        startExport("codegrid_backup.json") { out ->
                            out.write(ExportUtil.backupToJson(items, logs).toByteArray(Charsets.UTF_8))
                        }
                    }
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        // 关于与更新
        SettingsCard {
            SettingsRow(
                icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                title = when {
                    checkingUpdate -> "正在检查更新…"
                    downloading -> "下载中 ${(downloadProgress * 100).toInt()}%"
                    else -> "检查更新"
                },
                subtitle = "当前版本 v${viewModel.versionName}",
                onClick = {
                    if (checkingUpdate || downloading) return@SettingsRow
                    checkingUpdate = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            AppUpdater.checkLatest(viewModel.versionName)
                        }
                        checkingUpdate = false
                        when (result) {
                            is AppUpdater.Result.UpToDate ->
                                Toast.makeText(context, "已是最新版本 v${viewModel.versionName}", Toast.LENGTH_SHORT).show()
                            is AppUpdater.Result.Error ->
                                messageDialog = result.message
                            is AppUpdater.Result.HasUpdate -> {
                                pendingRelease = result.info
                                showUpdateDialog = true
                            }
                        }
                    }
                }
            )
            SettingsRow(
                icon = { Icon(Icons.Rounded.Coffee, contentDescription = null) },
                title = "请作者喝一杯咖啡",
                subtitle = "如果码格对你有帮助，欢迎支持作者",
                onClick = onOpenSupport
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "码格 CodeGrid · 纯本地离线库存管理\n所有数据仅保存在本设备，不联网、无登录、无广告",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(Modifier.height(24.dp))
    }

    if (showThresholdDialog) {
        ThresholdDialog(
            current = threshold,
            onDismiss = { showThresholdDialog = false },
            onConfirm = { value ->
                showThresholdDialog = false
                scope.launch { viewModel.settings.setLowStockThreshold(value) }
            }
        )
    }

    messageDialog?.let { message ->
        AlertDialog(
            onDismissRequest = { messageDialog = null },
            title = { Text("提示") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { messageDialog = null }) { Text("确定") } }
        )
    }

    pendingImport?.let { result ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("确认导入备份？") },
            text = {
                Text(
                    "将用备份里的 ${result.items.size} 件商品、${result.logs.size} 条流水和 ${result.coverCount} 张封面" +
                        "替换本机现有全部数据，导入后无法撤销。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                viewModel.repository.replaceAll(result.items, result.logs)
                            }
                            Toast.makeText(
                                context,
                                "导入完成：${result.items.size} 件商品 · ${result.coverCount} 张照片",
                                Toast.LENGTH_LONG
                            ).show()
                        } catch (e: Exception) {
                            messageDialog = "写入数据失败：${e.message}"
                        }
                    }
                }) { Text("确认导入") }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text("取消") }
            }
        )
    }

    val release = pendingRelease
    if (showUpdateDialog && release != null) {
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = { Text("发现新版本 v${release.version}") },
            text = { Text(release.notes.ifBlank { "是否立即下载并安装？" }) },
            confirmButton = {
                TextButton(onClick = {
                    showUpdateDialog = false
                    if (!UpdateInstaller.canInstall(context)) {
                        Toast.makeText(context, "请先允许本应用安装更新，授权后请重新检查更新", Toast.LENGTH_LONG).show()
                        UpdateInstaller.openInstallPermissionSettings(context)
                        return@TextButton
                    }
                    downloading = true
                    downloadProgress = 0f
                    scope.launch {
                        try {
                            val apk = withContext(Dispatchers.IO) {
                                UpdateInstaller.downloadApk(context, release) { downloaded, total ->
                                    if (total > 0) downloadProgress = downloaded.toFloat() / total
                                }
                            }
                            downloading = false
                            UpdateInstaller.installApk(context, apk)
                        } catch (e: Exception) {
                            downloading = false
                            messageDialog = "下载失败：${e.message}"
                        }
                    }
                }) { Text("立即更新") }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateDialog = false }) { Text("稍后") }
            }
        )
    }
}

@Composable
private fun AppearanceSection(
    themeMode: ThemeMode,
    glassTransparency: Int,
    onSelectMode: (ThemeMode) -> Unit,
    onTransparencyChange: (Int) -> Unit
) {
    var sliderValue by remember(themeMode) { mutableStateOf(glassTransparency.toFloat()) }
    // 拖动过程中先更新本地状态，松手后才写入 DataStore，避免频繁落盘和界面闪烁
    LaunchedEffect(glassTransparency) {
        sliderValue = glassTransparency.toFloat()
    }

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = "外观模式",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "深色 / 浅色 / 透明玻璃（可拉透明度）/ 跟随系统",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        // 两行两列，避免「跟随系统」「透明玻璃」文字被挤换行；
        // 四个选项用同一段参考文字测量，字号保持一致
        val longestModeLabel = remember { ThemeMode.entries.maxByOrNull { it.label.length }?.label.orEmpty() }
        ThemeMode.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = {
                            AutoSizeText(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1,
                                sizeReferenceText = longestModeLabel
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        if (themeMode == ThemeMode.GLASS) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "玻璃透明度",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${sliderValue.toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = { onTransparencyChange(sliderValue.toInt()) },
                valueRange = AppSettings.MIN_GLASS_TRANSPARENCY.toFloat()..AppSettings.MAX_GLASS_TRANSPARENCY.toFloat(),
                steps = 0,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "越大越透明，0% 为不透明玻璃；松手自动保存",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .glassBorder(shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (LocalIsGlassTheme.current) 0.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) { content() }
    }
}

@Composable
private fun SettingsRow(
    icon: (@Composable () -> Unit)?,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            icon()
            Spacer(Modifier.size(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ThresholdDialog(
    current: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var text by remember(current) { mutableStateOf(current.toString()) }
    val parsed = text.toIntOrNull()
    val valid = parsed != null && parsed >= 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("低库存预警阈值") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { input ->
                    if (input.all { it.isDigit() } && input.length <= 5) text = input
                },
                label = { Text("低于该数量时标红") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let(onConfirm) }, enabled = valid) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
