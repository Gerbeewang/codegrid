package com.codegrid.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

/**
 * 库存仓储层：所有会改变库存的写操作都在这里集中处理，
 * 通过 [AppDatabase.withTransaction] 保证「商品库存」与「流水记录」在同一事务内。
 *
 * 规则：库存一旦归零，商品自动归档（deleted = true），不再出现在货架。
 * 归档商品的流水与封面仍保留，撤销最后一笔扣减或再次入库可恢复上架。
 */
class StockRepository(
    private val db: AppDatabase
) {
    private val itemDao = db.itemDao()
    private val logDao = db.stockLogDao()

    val items: Flow<List<Item>> = itemDao.observeAll()
    val logs: Flow<List<StockLog>> = logDao.observeAll()

    fun observeItem(id: Long): Flow<Item?> = itemDao.observeById(id)
    fun observeItemLogs(id: Long): Flow<List<StockLog>> = logDao.observeByItem(id)

    /** 一次库存写操作的结果。 */
    sealed class OpResult {
        data class Ok(val item: Item, val logId: Long) : OpResult()
        data class NotFound(val barcode: String) : OpResult()
        data class Error(val message: String) : OpResult()
    }

    suspend fun findByBarcode(barcode: String): Item? = itemDao.findActiveByBarcode(barcode)

    /** 含已归档（库存曾归零）商品：入库时用于恢复上架。 */
    suspend fun findAnyByBarcode(barcode: String): Item? = itemDao.findAnyByBarcode(barcode)

    suspend fun getItem(id: Long): Item? = itemDao.findActiveById(id)

    suspend fun getAllItemsOnce(): List<Item> = itemDao.getAllOnce()

    suspend fun getAllLogsOnce(): List<StockLog> = logDao.getAllOnce()

    /** 归档旧版本遗留的 0 库存商品（一次性）。 */
    suspend fun archiveZeroStockItems() {
        db.withTransaction { itemDao.archiveZeroStock() }
    }

    /**
     * 新建商品并写入初始入库流水。
     * @return 新商品 id
     */
    suspend fun createItem(
        barcode: String?,
        name: String,
        note: String,
        coverPath: String?,
        initialStock: Int
    ): Long = db.withTransaction {
        val safeStock = initialStock.coerceAtLeast(0)
        val now = System.currentTimeMillis()
        val cleanBarcode = barcode?.trim()?.takeIf { it.isNotEmpty() }
        val id = itemDao.insert(
            Item(
                barcode = cleanBarcode,
                name = name.trim(),
                note = note.trim(),
                coverPath = coverPath,
                stock = safeStock,
                deleted = safeStock <= 0,
                createdAt = now,
                updatedAt = now
            )
        )
        if (safeStock > 0) {
            logDao.insert(
                StockLog(
                    itemId = id,
                    itemNameSnapshot = name.trim(),
                    itemBarcodeSnapshot = cleanBarcode,
                    itemCoverSnapshot = coverPath,
                    action = StockAction.CREATE.name,
                    delta = safeStock,
                    stockAfter = safeStock,
                    createdAt = now
                )
            )
        }
        id
    }

    /**
     * 按条码增减库存（正数入库，负数出库）。
     * 若条码对应的是已归档（库存曾归零）商品，入库时会自动恢复上架。
     */
    suspend fun changeStockByBarcode(barcode: String, delta: Int): OpResult {
        return db.withTransaction {
            val item = if (delta > 0) {
                itemDao.findAnyByBarcode(barcode)
            } else {
                itemDao.findActiveByBarcode(barcode)
            } ?: return@withTransaction OpResult.NotFound(barcode)
            changeStockInternal(item, delta, allowNegative = false)
        }
    }

    suspend fun changeStockById(id: Long, delta: Int): OpResult {
        return db.withTransaction {
            val item = itemDao.findById(id) ?: return@withTransaction OpResult.Error("商品不存在")
            changeStockInternal(item, delta, allowNegative = false)
        }
    }

    /**
     * 库存为 0 时用户选择「强行扣减」：允许库存变为负数并记录出库流水。
     */
    suspend fun forceOutByBarcode(barcode: String): OpResult {
        return db.withTransaction {
            val item = itemDao.findActiveByBarcode(barcode) ?: return@withTransaction OpResult.NotFound(barcode)
            changeStockInternal(item, -1, allowNegative = true)
        }
    }

    /** 按商品 id 强行扣减（无条码商品也适用）。 */
    suspend fun forceOutById(id: Long): OpResult {
        return db.withTransaction {
            val item = itemDao.findActiveById(id) ?: return@withTransaction OpResult.Error("商品不存在")
            changeStockInternal(item, -1, allowNegative = true)
        }
    }

    private suspend fun changeStockInternal(item: Item, delta: Int, allowNegative: Boolean): OpResult {
        val newStock = item.stock + delta
        if (!allowNegative && newStock < 0) {
            return OpResult.Error("库存不足（当前 ${item.stock}）")
        }
        val now = System.currentTimeMillis()
        // 库存归零自动归档；由 0 恢复为正数时自动重新上架。
        val archived = if (newStock <= 0) true else false
        val updated = item.copy(stock = newStock, deleted = archived, updatedAt = now)
        itemDao.update(updated)
        val action = if (delta >= 0) StockAction.IN else StockAction.OUT
        val logId = logDao.insert(
            StockLog(
                itemId = item.id,
                itemNameSnapshot = item.name,
                itemBarcodeSnapshot = item.barcode,
                itemCoverSnapshot = item.coverPath,
                action = action.name,
                delta = delta,
                stockAfter = newStock,
                createdAt = now
            )
        )
        return OpResult.Ok(updated, logId)
    }

    /**
     * 直接设置库存为目标数量（手动调整弹窗）。目标为 0 时自动归档。
     */
    suspend fun setStock(id: Long, target: Int): OpResult {
        return db.withTransaction {
            val item = itemDao.findById(id) ?: return@withTransaction OpResult.Error("商品不存在")
            val safeTarget = target.coerceAtLeast(0)
            if (safeTarget == item.stock) return@withTransaction OpResult.Ok(item, 0L)
            val now = System.currentTimeMillis()
            val updated = item.copy(
                stock = safeTarget,
                deleted = safeTarget <= 0,
                updatedAt = now
            )
            itemDao.update(updated)
            val logId = logDao.insert(
                StockLog(
                    itemId = item.id,
                    itemNameSnapshot = item.name,
                    itemBarcodeSnapshot = item.barcode,
                    itemCoverSnapshot = item.coverPath,
                    action = StockAction.ADJUST.name,
                    delta = safeTarget - item.stock,
                    stockAfter = safeTarget,
                    createdAt = now
                )
            )
            OpResult.Ok(updated, logId)
        }
    }

    /**
     * 撤销一条未撤销的流水：库存回滚到操作前的数值。
     * 若回滚后库存为正，已归档商品会自动恢复上架。
     */
    suspend fun revertLog(logId: Long): OpResult {
        return db.withTransaction {
            val log = logDao.findById(logId) ?: return@withTransaction OpResult.Error("流水不存在")
            if (log.reverted) return@withTransaction OpResult.Error("该记录已撤销")
            val item = itemDao.findById(log.itemId) ?: return@withTransaction OpResult.Error("商品已删除，无法撤销")
            val restored = item.stock - log.delta
            val now = System.currentTimeMillis()
            val updated = item.copy(
                stock = restored,
                deleted = restored <= 0,
                updatedAt = now
            )
            itemDao.update(updated)
            logDao.markReverted(logId)
            OpResult.Ok(updated, logId)
        }
    }

    suspend fun updateItem(item: Item) {
        itemDao.update(item.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteItem(id: Long) {
        db.withTransaction {
            itemDao.deleteById(id)
        }
    }
}
