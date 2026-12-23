package com.codegrid.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 商品（SKU）。
 *
 * @property barcode 条形码内容；无条码商品为 null（允许手动建档）。
 * @property name 商品名称，选填；为空时 UI 用条码后 4 位或「未命名商品」兜底展示。
 * @property note 分类 / 备注。
 * @property coverPath 实拍封面图在 App 私有目录中的绝对路径；未拍照时为 null。
 * @property stock 当前库存数量，必须 >= 0。
 * @property lowStockThreshold 可选的单品覆盖阈值；为 null 时使用全局默认阈值。
 */
@Entity(
    tableName = "items",
    indices = [Index(value = ["barcode"], unique = true)]
)
data class Item(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val barcode: String? = null,
    val name: String = "",
    val note: String = "",
    val coverPath: String? = null,
    @ColumnInfo(defaultValue = "0")
    val stock: Int = 0,
    val lowStockThreshold: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
