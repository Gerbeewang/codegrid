package com.codegrid.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 流水动作类型。存储时使用字符串枚举名，便于导出与后续扩展。
 */
enum class StockAction {
    /** 入库（手动 +1 或补货） */
    IN,
    /** 出库（扫码核销或手动 -1） */
    OUT,
    /** 手动调整为目标库存 */
    ADJUST,
    /** 新建商品时的初始入库 */
    CREATE
}

/**
 * 出入库流水。
 *
 * @property itemId 关联商品；删除商品时流水一并删除（ON DELETE CASCADE）
 * @property itemNameSnapshot 操作时的商品名称快照，商品被改名/删除后仍能正确显示
 * @property itemBarcodeSnapshot 操作时的条码快照
 * @property itemCoverSnapshot 操作时的封面路径快照
 * @property delta 库存变化量：正数为入库/增加，负数为出库/减少
 * @property stockAfter 操作完成后的库存
 * @property createdAt 操作时间戳（毫秒）
 * @property reverted 是否已撤销；撤销后库存回滚，流水保留但标记为已撤销
 */
@Entity(
    tableName = "stock_logs",
    foreignKeys = [
        ForeignKey(
            entity = Item::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("itemId"), Index("createdAt")]
)
data class StockLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val itemId: Long,
    val itemNameSnapshot: String = "",
    val itemBarcodeSnapshot: String? = null,
    val itemCoverSnapshot: String? = null,
    val action: String,
    val delta: Int,
    val stockAfter: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val reverted: Boolean = false
)
