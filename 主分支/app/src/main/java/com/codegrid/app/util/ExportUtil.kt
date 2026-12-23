package com.codegrid.app.util

import com.codegrid.app.data.Item
import com.codegrid.app.data.StockAction
import com.codegrid.app.data.StockLog
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 数据导出工具：CSV 表格与完整 JSON 备份。
 *
 * v0.1.0 先保证 CSV 与 JSON 导出可用，ZIP 打包 / 恢复预留接口。
 */
object ExportUtil {

    /** 商品列表导出为 CSV（UTF-8 with BOM，Excel/WPS 可直接打开）。 */
    fun itemsToCsv(items: List<Item>): String {
        val sb = StringBuilder()
        // BOM，避免 Excel 打开中文乱码。
        sb.append('\uFEFF')
        sb.append("id,barcode,name,note,stock,lowStockThreshold,updatedAt\n")
        items.forEach { item ->
            sb.append(item.id).append(',')
            sb.append(csvEscape(item.barcode.orEmpty())).append(',')
            sb.append(csvEscape(item.name)).append(',')
            sb.append(csvEscape(item.note)).append(',')
            sb.append(item.stock).append(',')
            sb.append(item.lowStockThreshold?.toString().orEmpty()).append(',')
            sb.append(item.updatedAt).append('\n')
        }
        return sb.toString()
    }

    /** 流水记录导出为 CSV（UTF-8 with BOM）。 */
    fun logsToCsv(logs: List<StockLog>): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("id,itemId,itemName,barcode,action,delta,stockAfter,createdAt,reverted\n")
        logs.forEach { log ->
            sb.append(log.id).append(',')
            sb.append(log.itemId).append(',')
            sb.append(csvEscape(log.itemNameSnapshot)).append(',')
            sb.append(csvEscape(log.itemBarcodeSnapshot.orEmpty())).append(',')
            sb.append(csvEscape(log.action)).append(',')
            sb.append(log.delta).append(',')
            sb.append(log.stockAfter).append(',')
            sb.append(log.createdAt).append(',')
            sb.append(if (log.reverted) "1" else "0").append('\n')
        }
        return sb.toString()
    }

    /**
     * 完整备份为 JSON（商品 + 流水）。
     * 结构稳定，后续可扩展到 ZIP（附带封面图压缩包）。
     */
    fun backupToJson(items: List<Item>, logs: List<StockLog>): String {
        val root = JSONObject()
        root.put("app", "CodeGrid")
        root.put("schema", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val itemsArray = JSONArray()
        items.forEach { item ->
            itemsArray.put(JSONObject().apply {
                put("id", item.id)
                put("barcode", item.barcode)
                put("name", item.name)
                put("note", item.note)
                put("coverPath", item.coverPath)
                put("stock", item.stock)
                put("lowStockThreshold", item.lowStockThreshold ?: JSONObject.NULL)
                put("createdAt", item.createdAt)
                put("updatedAt", item.updatedAt)
            })
        }
        val logsArray = JSONArray()
        logs.forEach { log ->
            logsArray.put(JSONObject().apply {
                put("id", log.id)
                put("itemId", log.itemId)
                put("itemName", log.itemNameSnapshot)
                put("barcode", log.itemBarcodeSnapshot)
                put("action", log.action)
                put("delta", log.delta)
                put("stockAfter", log.stockAfter)
                put("createdAt", log.createdAt)
                put("reverted", log.reverted)
            })
        }
        root.put("items", itemsArray)
        root.put("logs", logsArray)
        return root.toString(2)
    }

    /** 动作名转中文展示。 */
    fun actionLabel(action: String): String = when (action) {
        StockAction.IN.name -> "入库"
        StockAction.OUT.name -> "出库"
        StockAction.ADJUST.name -> "手动调整"
        StockAction.CREATE.name -> "建档入库"
        else -> action
    }

    fun formatTime(millis: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return format.format(Date(millis))
    }

    private fun csvEscape(raw: String): String {
        if (raw.isEmpty()) return ""
        val needsQuote = raw.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) "\"" + raw.replace("\"", "\"\"") + "\"" else raw
    }
}
