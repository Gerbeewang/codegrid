package com.codegrid.app.ui.shelf

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codegrid.app.data.Item
import com.codegrid.app.data.StockRepository
import com.codegrid.app.ui.AppViewModel
import com.codegrid.app.ui.components.AutoSizeText
import com.codegrid.app.ui.components.CoverImage
import com.codegrid.app.ui.components.StockBadge
import com.codegrid.app.ui.components.StockInputDialog
import com.codegrid.app.ui.components.displayName
import com.codegrid.app.ui.theme.LocalIsGlassTheme
import com.codegrid.app.ui.theme.glassBorder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

private enum class ShelfFilter(val label: String) {
    ALL("全部"),
    IN_STOCK("现货"),
    LOW("低库存"),
    SOLD_OUT("已售罄")
}

@Composable
fun ShelfScreen(
    viewModel: AppViewModel,
    onOpenItem: (Long) -> Unit
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val threshold by viewModel.lowStockThreshold.collectAsStateWithLifecycle()
    val columns by viewModel.gridColumns.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var keyword by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ShelfFilter.ALL) }
    var editingStockItem by remember { mutableStateOf<Item?>(null) }

    val filtered = remember(items, keyword, filter, threshold) {
        items.filter { item ->
            val matchesKeyword = keyword.isBlank() ||
                item.name.contains(keyword, ignoreCase = true) ||
                item.note.contains(keyword, ignoreCase = true) ||
                (item.barcode?.contains(keyword, ignoreCase = true) == true)
            if (!matchesKeyword) return@filter false
            when (filter) {
                ShelfFilter.ALL -> true
                ShelfFilter.IN_STOCK -> item.stock > 0
                ShelfFilter.LOW -> item.stock > 0 && item.stock < threshold
                ShelfFilter.SOLD_OUT -> item.stock <= 0
            }
        }
    }

    Column(modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()) {
        // 顶部标题栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "货架",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "共 ${items.size} 件",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 搜索框
        OutlinedTextField(
            value = keyword,
            onValueChange = { keyword = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            placeholder = { Text("搜索名称 / 备注 / 条码") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (keyword.isNotEmpty()) {
                    IconButton(onClick = { keyword = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "清空搜索")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { })
        )

        // 筛选标签
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShelfFilter.entries.forEach { option ->
                FilterChip(
                    selected = filter == option,
                    onClick = { filter = option },
                    label = { Text(option.label, maxLines = 1, softWrap = false) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (items.isEmpty()) "货架空空如也" else "没有匹配的商品",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (items.isEmpty()) "去「入库」扫一下条码，开始建第一个商品" else "试试换个关键词或筛选条件",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    ShelfItemCard(
                        item = item,
                        lowStock = item.stock < (item.lowStockThreshold ?: threshold),
                        onClick = { onOpenItem(item.id) },
                        onStockClick = { editingStockItem = item },
                        onDecrement = {
                            if (item.stock <= 0) {
                                Toast.makeText(context, "库存已为 0", Toast.LENGTH_SHORT).show()
                            } else {
                                scope.launch {
                                    val result = viewModel.repository.changeStockById(item.id, -1)
                                    if (result is StockRepository.OpResult.Error) {
                                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        onIncrement = {
                            scope.launch {
                                val result = viewModel.repository.changeStockById(item.id, 1)
                                if (result is StockRepository.OpResult.Error) {
                                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    editingStockItem?.let { item ->
        StockInputDialog(
            title = "修改库存 · ${displayName(item.name, item.barcode)}",
            currentStock = item.stock,
            onDismiss = { editingStockItem = null },
            onConfirm = { value ->
                editingStockItem = null
                scope.launch {
                    val result = viewModel.repository.setStock(item.id, value)
                    if (result is StockRepository.OpResult.Error) {
                        Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun ShelfItemCard(
    item: Item,
    lowStock: Boolean,
    onClick: () -> Unit,
    onStockClick: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .glassBorder(shape)
            .clickable(onClick = onClick),
        shape = shape,
        elevation = CardDefaults.cardElevation(defaultElevation = if (LocalIsGlassTheme.current) 0.dp else 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                CoverImage(
                    coverPath = item.coverPath,
                    contentDescription = item.name,
                    modifier = Modifier.fillMaxSize(),
                    corner = 14.dp
                )
                // 库存角标（点击数字直接改库存）
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onStockClick)
                ) {
                    StockBadge(stock = item.stock, lowStock = lowStock)
                }
            }

            Spacer(Modifier.height(8.dp))
            AutoSizeText(
                text = displayName(item.name, item.barcode),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
            )
            if (item.barcode != null) {
                AutoSizeText(
                    text = item.barcode,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                )
            }

            Spacer(Modifier.height(6.dp))
            // 底部大按钮：- / +
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BigStepButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "减少 1 个库存",
                    modifier = Modifier.weight(1f),
                    onClick = onDecrement
                )
                BigStepButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "增加 1 个库存",
                    modifier = Modifier.weight(1f),
                    onClick = onIncrement
                )
            }
        }
    }
}

@Composable
private fun BigStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(22.dp)
        )
    }
}
