package com.codegrid.app.ui.logs

import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codegrid.app.data.StockLog
import com.codegrid.app.ui.AppViewModel
import com.codegrid.app.ui.components.AutoSizeText
import com.codegrid.app.ui.components.CoverImage
import com.codegrid.app.ui.components.displayName
import com.codegrid.app.util.ExportUtil
import kotlinx.coroutines.launch

/**
 * 出入库流水页：按时间倒序显示全部操作记录，支持逐条撤销。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("出入库流水") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "暂无流水记录",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                items(logs, key = { it.id }) { log ->
                    LogRow(
                        log = log,
                        onRevert = {
                            scope.launch {
                                val result = viewModel.repository.revertLog(log.id)
                                when (result) {
                                    is com.codegrid.app.data.StockRepository.OpResult.Ok ->
                                        Toast.makeText(context, "已撤销，库存回滚为 ${result.item.stock}", Toast.LENGTH_SHORT).show()
                                    is com.codegrid.app.data.StockRepository.OpResult.Error ->
                                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                    else -> Unit
                                }
                            }
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun LogRow(
    log: StockLog,
    onRevert: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverImage(
            coverPath = log.itemCoverSnapshot,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            corner = 10.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            AutoSizeText(
                text = displayName(log.itemNameSnapshot, log.itemBarcodeSnapshot),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(2.dp))
            AutoSizeText(
                text = "${ExportUtil.actionLabel(log.action)} ${if (log.delta >= 0) "+" else ""}${log.delta} · 余 ${log.stockAfter}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = ExportUtil.formatTime(log.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (log.reverted) {
            Text(
                text = "已撤销",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            TextButton(onClick = onRevert) {
                Text("撤销")
            }
        }
    }
}
