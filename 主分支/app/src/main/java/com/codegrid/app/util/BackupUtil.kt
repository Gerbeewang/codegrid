package com.codegrid.app.util

import android.content.Context
import com.codegrid.app.data.Item
import com.codegrid.app.data.StockLog
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 完整备份 / 恢复：把「商品 + 流水 + 全部封面照片」打成一个 ZIP 包，
 * 换手机时只需导出这个 ZIP，在新手机上导入即可恢复全部数据与封面。
 *
 * ZIP 结构：
 * ```
 * backup.json          商品与流水（封面字段存的是文件名，不依赖旧设备绝对路径）
 * covers/cover_1.jpg   封面图片原文件
 * ```
 *
 * 纯 JSON / ZIP 逻辑不依赖 Android Context，便于单元测试；带 Context 的包装函数负责读写 App 私有目录。
 */
object BackupUtil {

    const val BACKUP_JSON_NAME = "backup.json"
    const val COVERS_PREFIX = "covers/"
    const val SCHEMA = 2
    private const val MAX_ENTRY_BYTES = 32 * 1024 * 1024

    data class BackupItem(
        val id: Long,
        val barcode: String?,
        val name: String,
        val note: String,
        val coverFile: String?,
        val stock: Int,
        val lowStockThreshold: Int?,
        val createdAt: Long,
        val updatedAt: Long
    )

    data class BackupLog(
        val id: Long,
        val itemId: Long,
        val itemName: String,
        val barcode: String?,
        val coverFile: String?,
        val action: String,
        val delta: Int,
        val stockAfter: Int,
        val createdAt: Long,
        val reverted: Boolean
    )

    data class ParsedBackup(val items: List<BackupItem>, val logs: List<BackupLog>)

    data class ZipPayload(val json: String, val coverPaths: Map<String, String>)

    data class ImportResult(
        val ok: Boolean,
        val items: List<Item>,
        val logs: List<StockLog>,
        val coverCount: Int,
        val error: String? = null
    )

    /** 建议的备份文件名，例如 codegrid_backup_20261224_1030.zip。 */
    fun suggestedFileName(): String =
        "codegrid_backup_" + SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date()) + ".zip"

    // ---------------- 纯 JSON 逻辑 ----------------

    /**
     * 生成备份 JSON。
     * @param coverNameOf 把商品/流水里的封面绝对路径映射成 ZIP 内的文件名；不存在或无需打包返回 null
     */
    fun buildBackupJson(
        items: List<Item>,
        logs: List<StockLog>,
        coverNameOf: (String?) -> String?
    ): String {
        val root = JSONObject()
        root.put("app", "CodeGrid")
        root.put("schema", SCHEMA)
        root.put("exportedAt", System.currentTimeMillis())

        val itemsArray = JSONArray()
        items.forEach { item ->
            itemsArray.put(JSONObject().apply {
                put("id", item.id)
                put("barcode", item.barcode ?: JSONObject.NULL)
                put("name", item.name)
                put("note", item.note)
                put("coverFile", coverNameOf(item.coverPath) ?: JSONObject.NULL)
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
                put("barcode", log.itemBarcodeSnapshot ?: JSONObject.NULL)
                put("coverFile", coverNameOf(log.itemCoverSnapshot) ?: JSONObject.NULL)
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

    /** 解析备份 JSON；格式不对返回 null。兼容旧版只有 coverPath 的 JSON 备份。 */
    fun parseBackupJson(json: String): ParsedBackup? {
        return try {
            val root = JSONObject(json)
            val app = root.optString("app")
            if (app.isNotEmpty() && app != "CodeGrid") return null
            val itemsArray = root.optJSONArray("items") ?: return null

            val items = ArrayList<BackupItem>(itemsArray.length())
            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val coverFile = obj.optString("coverFile").takeIf { it.isNotEmpty() }
                    ?: obj.optString("coverPath").takeIf { it.isNotEmpty() }
                items.add(
                    BackupItem(
                        id = obj.optLong("id", 0L),
                        barcode = obj.optNullableString("barcode"),
                        name = obj.optString("name", ""),
                        note = obj.optString("note", ""),
                        coverFile = coverFile,
                        stock = obj.optInt("stock", 0),
                        lowStockThreshold = if (obj.isNull("lowStockThreshold")) null else obj.optInt("lowStockThreshold"),
                        createdAt = obj.optLong("createdAt", 0L),
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                )
            }

            val logsArray = root.optJSONArray("logs")
            val logs = ArrayList<BackupLog>(logsArray?.length() ?: 0)
            if (logsArray != null) {
                for (i in 0 until logsArray.length()) {
                    val obj = logsArray.optJSONObject(i) ?: continue
                    logs.add(
                        BackupLog(
                            id = obj.optLong("id", 0L),
                            itemId = obj.optLong("itemId", 0L),
                            itemName = obj.optString("itemName", ""),
                            barcode = obj.optNullableString("barcode"),
                            coverFile = obj.optString("coverFile").takeIf { it.isNotEmpty() },
                            action = obj.optString("action", ""),
                            delta = obj.optInt("delta", 0),
                            stockAfter = obj.optInt("stockAfter", 0),
                            createdAt = obj.optLong("createdAt", 0L),
                            reverted = obj.optBoolean("reverted", false)
                        )
                    )
                }
            }
            ParsedBackup(items, logs)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 把解析出的备份转换成数据库实体，并把封面文件名解析成新设备上的绝对路径。
     * 孤儿流水（对应商品不在备份里）会被丢弃，避免外键约束失败。
     */
    fun applyParsed(
        parsed: ParsedBackup,
        coverPathOf: (String?) -> String?
    ): Pair<List<Item>, List<StockLog>> {
        val now = System.currentTimeMillis()
        val items = parsed.items.map { item ->
            Item(
                id = item.id,
                barcode = item.barcode?.trim()?.takeIf { it.isNotEmpty() },
                name = item.name,
                note = item.note,
                coverPath = coverPathOf(item.coverFile),
                stock = item.stock.coerceAtLeast(0),
                deleted = false,
                lowStockThreshold = item.lowStockThreshold,
                createdAt = if (item.createdAt > 0) item.createdAt else now,
                updatedAt = if (item.updatedAt > 0) item.updatedAt else now
            )
        }
        val itemIds = items.map { it.id }.toSet()
        val logs = parsed.logs
            .filter { it.itemId in itemIds }
            .map { log ->
                StockLog(
                    id = log.id,
                    itemId = log.itemId,
                    itemNameSnapshot = log.itemName,
                    itemBarcodeSnapshot = log.barcode,
                    itemCoverSnapshot = coverPathOf(log.coverFile),
                    action = log.action,
                    delta = log.delta,
                    stockAfter = log.stockAfter,
                    createdAt = log.createdAt,
                    reverted = log.reverted
                )
            }
        return items to logs
    }

    // ---------------- 纯 ZIP 逻辑 ----------------

    /** 把备份 JSON 与封面字节写成 ZIP。 */
    fun writeZip(json: String, covers: Map<String, ByteArray>, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(BACKUP_JSON_NAME))
            zip.write(json.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            covers.forEach { (name, bytes) ->
                val clean = sanitizeName(name) ?: return@forEach
                zip.putNextEntry(ZipEntry(COVERS_PREFIX + clean))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    /**
     * 读取备份 ZIP：返回 backup.json 文本与封面映射（ZIP 内文件名 → onCover 返回的新路径）。
     * 非 ZIP 或缺少 backup.json 返回 null。
     */
    fun readZip(input: InputStream, onCover: (String, ByteArray) -> String?): ZipPayload? {
        return try {
            var json: String? = null
            val coverPaths = LinkedHashMap<String, String>()
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val raw = entry.name.replace('\\', '/')
                    val baseName = raw.substringAfterLast('/')
                    val bytes = readLimited(zip) ?: return null
                    when {
                        raw == BACKUP_JSON_NAME || baseName == BACKUP_JSON_NAME ->
                            json = String(bytes, Charsets.UTF_8)
                        raw.startsWith(COVERS_PREFIX) || raw.contains("/covers/") -> {
                            val clean = sanitizeName(baseName)
                            if (clean != null) {
                                val newPath = onCover(clean, bytes)
                                if (newPath != null) coverPaths[clean] = newPath
                            }
                        }
                    }
                }
            }
            val text = json ?: return null
            ZipPayload(text, coverPaths)
        } catch (_: Exception) {
            null
        }
    }

    // ---------------- Android 包装 ----------------

    /** 导出完整备份 ZIP（商品 + 流水 + 存在的封面文件）到 [out]。 */
    fun exportBackup(
        context: Context,
        items: List<Item>,
        logs: List<StockLog>,
        out: OutputStream
    ): Boolean {
        return try {
            val coverBytes = LinkedHashMap<String, ByteArray>()
            fun register(path: String?): String? {
                if (path.isNullOrBlank()) return null
                val file = File(path)
                if (!file.isFile) return null
                val name = sanitizeName(file.name) ?: return null
                if (!coverBytes.containsKey(name)) {
                    val bytes = try {
                        file.readBytes()
                    } catch (_: Exception) {
                        return null
                    }
                    coverBytes[name] = bytes
                }
                return name
            }
            val json = buildBackupJson(items, logs) { register(it) }
            writeZip(json, coverBytes, out)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 读取备份文件（ZIP 或旧版 JSON），把封面写入当前 App 私有目录，返回可用于替换数据库的实体列表。
     * 调用方负责把结果写入数据库（见 StockRepository.replaceAll）。
     */
    fun importBackup(context: Context, input: InputStream): ImportResult {
        return try {
            val buffered = if (input.markSupported()) input else BufferedInputStream(input)
            buffered.mark(4)
            val head = ByteArray(2)
            val n = buffered.read(head)
            buffered.reset()
            if (n <= 0) return ImportResult(false, emptyList(), emptyList(), 0, "备份文件为空")

            val isZip = n >= 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
            if (isZip) {
                var coverCount = 0
                val payload = readZip(buffered) { _, bytes ->
                    val saved = saveImportedCover(context, bytes)
                    if (saved != null) coverCount++
                    saved
                } ?: return ImportResult(false, emptyList(), emptyList(), 0, "备份文件已损坏，或不是码格导出的 ZIP 备份包")
                val parsed = parseBackupJson(payload.json)
                    ?: return ImportResult(false, emptyList(), emptyList(), 0, "备份包内的数据格式无法识别")
                val (items, logs) = applyParsed(parsed) { name -> name?.let { payload.coverPaths[it] } }
                ImportResult(true, items, logs, coverCount, null)
            } else {
                // 兼容旧版纯 JSON 备份（不含封面）：封面路径在新设备上不存在则置空
                val text = buffered.readBytes().toString(Charsets.UTF_8)
                val parsed = parseBackupJson(text)
                    ?: return ImportResult(false, emptyList(), emptyList(), 0, "备份文件格式无法识别，请选择码格导出的 .zip 备份包")
                val (items, logs) = applyParsed(parsed) { path -> path?.takeIf { File(it).isFile } }
                ImportResult(true, items, logs, 0, null)
            }
        } catch (e: Exception) {
            ImportResult(false, emptyList(), emptyList(), 0, "读取备份失败：${e.message}")
        }
    }

    private fun saveImportedCover(context: Context, bytes: ByteArray): String? {
        return try {
            val dir = CoverStore.coverDir(context)
            val file = File(dir, "cover_${System.currentTimeMillis()}_${(1000..9999).random()}.jpg")
            file.writeBytes(bytes)
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    // ---------------- 工具 ----------------

    private fun sanitizeName(raw: String): String? {
        val name = raw.replace('\\', '/').substringAfterLast('/').trim()
        if (name.isEmpty() || name == "." || name == ".." || name.contains("..")) return null
        return name
    }

    private fun readLimited(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_ENTRY_BYTES) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key)) return null
        val value = optString(key)
        return value.takeIf { it.isNotEmpty() && it != "null" }
    }
}
