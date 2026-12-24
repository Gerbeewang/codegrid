package com.codegrid.app

import com.codegrid.app.data.Item
import com.codegrid.app.data.StockLog
import com.codegrid.app.util.BackupUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * 备份 JSON 与 ZIP 读写（含封面映射）的单元测试。
 */
class BackupUtilTest {

    private fun sampleItems() = listOf(
        Item(
            id = 1,
            barcode = "6901234567890",
            name = "CoffeeBean",
            note = "阿拉比卡",
            coverPath = "/data/old/covers/cover_1.jpg",
            stock = 5,
            createdAt = 1000,
            updatedAt = 2000
        ),
        Item(
            id = 2,
            barcode = null,
            name = "无条码商品",
            coverPath = null,
            stock = 0,
            createdAt = 1500,
            updatedAt = 1600
        )
    )

    private fun sampleLogs() = listOf(
        StockLog(
            id = 10,
            itemId = 1,
            itemNameSnapshot = "CoffeeBean",
            itemBarcodeSnapshot = "6901234567890",
            itemCoverSnapshot = "/data/old/covers/cover_1.jpg",
            action = "CREATE",
            delta = 5,
            stockAfter = 5,
            createdAt = 2000
        ),
        StockLog(
            id = 11,
            itemId = 2,
            itemNameSnapshot = "无条码商品",
            action = "OUT",
            delta = -1,
            stockAfter = 0,
            createdAt = 2100
        )
    )

    @Test
    fun jsonRoundTrip_preservesItemsAndCoverFileNames() {
        val json = BackupUtil.buildBackupJson(sampleItems(), sampleLogs()) { path ->
            path?.substringAfterLast('/')
        }
        val parsed = BackupUtil.parseBackupJson(json)
        assertNotNull(parsed)
        assertEquals(2, parsed!!.items.size)
        assertEquals(2, parsed.logs.size)
        assertEquals("cover_1.jpg", parsed.items[0].coverFile)
        assertNull(parsed.items[1].coverFile)
        assertEquals("阿拉比卡", parsed.items[0].note)
        assertEquals("cover_1.jpg", parsed.logs[0].coverFile)

        val (items, logs) = BackupUtil.applyParsed(parsed) { file -> file?.let { "/new/covers/$it" } }
        assertEquals("/new/covers/cover_1.jpg", items[0].coverPath)
        assertNull(items[1].coverPath)
        assertEquals("/new/covers/cover_1.jpg", logs[0].itemCoverSnapshot)
        assertEquals(2, logs.size)
    }

    @Test
    fun applyParsed_dropsOrphanLogs() {
        val json = BackupUtil.buildBackupJson(sampleItems(), sampleLogs().plus(
            StockLog(id = 12, itemId = 999, itemNameSnapshot = "孤儿", action = "OUT", delta = -1, stockAfter = 0)
        )) { null }
        val parsed = BackupUtil.parseBackupJson(json)!!
        val (_, logs) = BackupUtil.applyParsed(parsed) { null }
        assertEquals(2, logs.size)
        assertTrue(logs.none { it.id == 12L })
    }

    @Test
    fun zipRoundTrip_readsJsonAndCovers() {
        val coverBytes = byteArrayOf(1, 2, 3, 4, 5)
        val json = BackupUtil.buildBackupJson(sampleItems(), sampleLogs()) { "cover_1.jpg" }
        val bos = ByteArrayOutputStream()
        BackupUtil.writeZip(json, mapOf("cover_1.jpg" to coverBytes), bos)

        val seen = LinkedHashMap<String, ByteArray>()
        val payload = BackupUtil.readZip(ByteArrayInputStream(bos.toByteArray())) { name, bytes ->
            seen[name] = bytes
            "/new/covers/$name"
        }
        assertNotNull(payload)
        assertEquals(1, seen.size)
        assertTrue(seen["cover_1.jpg"]!!.contentEquals(coverBytes))
        assertEquals("/new/covers/cover_1.jpg", payload!!.coverPaths["cover_1.jpg"])

        val parsed = BackupUtil.parseBackupJson(payload.json)!!
        val (items, _) = BackupUtil.applyParsed(parsed) { name -> name?.let { payload.coverPaths[it] } }
        assertEquals("/new/covers/cover_1.jpg", items[0].coverPath)
    }

    @Test
    fun readZip_rejectsNonZip() {
        val payload = BackupUtil.readZip(ByteArrayInputStream("not a zip".toByteArray())) { _, _ -> null }
        assertNull(payload)
    }

    @Test
    fun parseBackupJson_rejectsForeignJson() {
        assertNull(BackupUtil.parseBackupJson("{not json"))
        assertNull(BackupUtil.parseBackupJson("""{"app":"OtherApp","items":[]}"""))
    }

    @Test
    fun suggestedFileName_endsWithZip() {
        assertTrue(BackupUtil.suggestedFileName().startsWith("codegrid_backup_"))
        assertTrue(BackupUtil.suggestedFileName().endsWith(".zip"))
    }
}
