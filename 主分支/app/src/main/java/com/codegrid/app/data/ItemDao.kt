package com.codegrid.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {

    /** 货架只展示未归档商品。 */
    @Query("SELECT * FROM items WHERE deleted = 0 ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE deleted = 0 ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<Item>

    @Query("SELECT * FROM items WHERE id = :id AND deleted = 0")
    fun observeById(id: Long): Flow<Item?>

    /** 仅查未归档商品（货架操作 / 出库）。 */
    @Query("SELECT * FROM items WHERE barcode = :barcode AND deleted = 0 LIMIT 1")
    suspend fun findActiveByBarcode(barcode: String): Item?

    @Query("SELECT * FROM items WHERE id = :id AND deleted = 0")
    suspend fun findActiveById(id: Long): Item?

    /** 包含已归档商品（撤销、入库恢复、内部使用）。 */
    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun findById(id: Long): Item?

    @Query("SELECT * FROM items WHERE barcode = :barcode LIMIT 1")
    suspend fun findAnyByBarcode(barcode: String): Item?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: Item): Long

    @Update
    suspend fun update(item: Item)

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** 旧版本遗留的 0 库存商品：启动时自动归档。 */
    @Query("UPDATE items SET deleted = 1 WHERE stock <= 0 AND deleted = 0")
    suspend fun archiveZeroStock()
}
