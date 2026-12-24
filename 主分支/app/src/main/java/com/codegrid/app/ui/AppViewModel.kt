package com.codegrid.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.codegrid.app.CodeGridApp
import com.codegrid.app.data.Item
import com.codegrid.app.data.StockLog
import com.codegrid.app.data.StockRepository
import com.codegrid.app.settings.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * 全局共享的 ViewModel：把仓储、设置与反馈工具暴露给各页面。
 * 数据全部来自本地 Room 与 DataStore。
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as CodeGridApp
    val repository: StockRepository = app.repository
    val settings = app.settings
    val feedback = app.feedback

    val items: StateFlow<List<Item>> = repository.items
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<StockLog>> = repository.logs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lowStockThreshold: StateFlow<Int> = settings.lowStockThreshold
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3)

    val soundEnabled: StateFlow<Boolean> = settings.soundEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val vibrateEnabled: StateFlow<Boolean> = settings.vibrateEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val gridColumns: StateFlow<Int> = settings.gridColumns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 2)

    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val glassTransparency: StateFlow<Int> = settings.glassTransparency
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 30)

    val versionName: String
        get() = com.codegrid.app.BuildConfig.VERSION_NAME
}
