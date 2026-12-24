package com.codegrid.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StockLogDao {

    @Query("SELECT * FROM stock_logs ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<StockLog>>

    @Query("SELECT * FROM stock_logs ORDER BY createdAt DESC, id DESC")
    suspend fun getAllOnce(): List<StockLog>

    @Query("SELECT * FROM stock_logs WHERE itemId = :itemId ORDER BY createdAt DESC, id DESC")
    fun observeByItem(itemId: Long): Flow<List<StockLog>>

    @Query("SELECT * FROM stock_logs WHERE id = :id")
    suspend fun findById(id: Long): StockLog?

    @Insert
    suspend fun insert(log: StockLog): Long

    @Query("UPDATE stock_logs SET reverted = 1 WHERE id = :id")
    suspend fun markReverted(id: Long)

    @Query("DELETE FROM stock_logs")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<StockLog>)
}
