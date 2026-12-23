package com.codegrid.app.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 预留：接收 PackageInstaller 状态回调（v0.1.0 使用系统安装器 Intent，暂不依赖此回调）。
 */
class AppUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        // 预留扩展：后续可切换为 PackageInstaller.Session 静默安装并在此接收结果。
    }
}
