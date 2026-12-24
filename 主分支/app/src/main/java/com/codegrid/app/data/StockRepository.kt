package com.codegrid.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

/**
 * 库存仓储层：所有会改变库存的写操作都在这里集中处理，
 * 通过 [AppDatabase.withTransaction] 保证「商品库存」与「流水记录」在同一事务内。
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

    suspend fun findByBarcode(barcode: String): Item? = itemDao.findByBarcode(barcode)

    suspend fun getItem(id: Long): Item? = itemDao.findById(id)

    suspend fun getAllItemsOnce(): List<Item> = itemDao.getAllOnce()

    suspend fun getAllLogsOnce(): List<StockLog> = logDao.getAllOnce()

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
     */
    suspend fun changeStockByBarcode(barcode: String, delta: Int): OpResult {
        return db.withTransaction {
            val item = itemDao.findByBarcode(barcode) ?: return@withTransaction OpResult.NotFound(barcode)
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
            val item = itemDao.findByBarcode(barcode) ?: return@withTransaction OpResult.NotFound(barcode)
            changeStockInternal(item, -1, allowNegative = true)
        }
    }

    /** 按商品 id 强行扣减（无条码商品也适用）。 */
    suspend fun forceOutById(id: Long): OpResult {
        return db.withTransaction {
            val item = itemDao.findById(id) ?: return@withTransaction OpResult.Error("商品不存在")
            changeStockInternal(item, -1, allowNegative = true)
        }
    }

    private suspend fun changeStockInternal(item: Item, delta: Int, allowNegative: Boolean): OpResult {
        val newStock = item.stock + delta
        if (!allowNegative && newStock < 0) {
            return OpResult.Error("库存不足（当前 ${item.stock}）")
        }
        val now = System.currentTimeMillis()
        itemDao.updateStock(item.id, newStock, now)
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
        return OpResult.Ok(item.copy(stock = newStock, updatedAt = now), logId)
    }

    /**
     * 直接设置库存为目标数量（手动调整弹窗）。
     */
    suspend fun setStock(id: Long, target: Int): OpResult {
        return db.withTransaction {
            val item = itemDao.findById(id) ?: return@withTransaction OpResult.Error("商品不存在")
            val safeTarget = target.coerceAtLeast(0)
            if (safeTarget == item.stock) return@withTransaction OpResult.Ok(item, 0L)
            val now = System.currentTimeMillis()
            itemDao.updateStock(id, safeTarget, now)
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
            OpResult.Ok(item.copy(stock = safeTarget, updatedAt = now), logId)
        }
    }

    /**
     * 撤销一条未撤销的流水：库存回滚到操作前的数值。
     */
    suspend fun revertLog(logId: Long): OpResult {
        return db.withTransaction {
            val log = logDao.findById(logId) ?: return@withTransaction OpResult.Error("流水不存在")
            if (log.reverted) return@withTransaction OpResult.Error("该记录已撤销")
            val item = itemDao.findById(log.itemId) ?: return@withTransaction OpResult.Error("商品已删除，无法撤销")
            val restored = item.stock - log.delta
            val now = System.currentTimeMillis()
            itemDao.updateStock(item.id, restored, now)
            logDao.markReverted(logId)
            OpResult.Ok(item.copy(stock = restored, updatedAt = now), logId)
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

    /**
     * 用导入的备份整体替换本机数据（商品 + 流水）。
     * 先清空流水再清空商品，避免外键约束；全部在同一事务里完成。
     */
    suspend fun replaceAll(items: List<Item>, logs: List<StockLog>) {
        db.withTransaction {
            logDao.clearAll()
            itemDao.clearAll()
            if (items.isNotEmpty()) itemDao.insertAll(items)
            if (logs.isNotEmpty()) logDao.insertAll(logs)
        }
    }
}
