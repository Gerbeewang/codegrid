package com.codegrid.app

import android.app.Application
import com.codegrid.app.data.AppDatabase
import com.codegrid.app.data.StockRepository
import com.codegrid.app.settings.AppSettings
import com.codegrid.app.util.FeedbackHelper

/**
 * 全局 Application：持有单例依赖，避免 Compose 页面反复创建。
 */
class CodeGridApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val repository: StockRepository by lazy { StockRepository(database) }
    val settings: AppSettings by lazy { AppSettings(this) }
    val feedback: FeedbackHelper by lazy { FeedbackHelper(this) }
}
