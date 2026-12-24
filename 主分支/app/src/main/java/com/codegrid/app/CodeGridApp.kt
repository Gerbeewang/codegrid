package com.codegrid.app

import android.app.Application
import com.codegrid.app.data.AppDatabase
import com.codegrid.app.data.StockRepository
import com.codegrid.app.settings.AppSettings
import com.codegrid.app.util.FeedbackHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 全局 Application：持有单例依赖，避免 Compose 页面反复创建。
 */
class CodeGridApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val repository: StockRepository by lazy { StockRepository(database) }
    val settings: AppSettings by lazy { AppSettings(this) }
    val feedback: FeedbackHelper by lazy { FeedbackHelper(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // 旧版本遗留的 0 库存商品：启动时自动归档，不再显示在货架。
        appScope.launch {
            try {
                repository.archiveZeroStockItems()
            } catch (_: Exception) {
            }
        }
    }
}
