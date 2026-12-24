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
 * @property stock 当前库存数量，必须 >= 0；为 0 时在货架「已售罄」栏目展示，不删除商品。
 * @property deleted 历史兼容字段（v0.1.1 曾用于库存归零自动下架，现已废弃）：恒为 false。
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
    /** 兼容 v0.1.1 数据库结构保留的列，已不再写入；库存归零商品保持上架并显示在「已售罄」。 */
    @ColumnInfo(defaultValue = "0")
    val deleted: Boolean = false,
    val lowStockThreshold: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
