package com.codegrid.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codegrid.app.ui.AppNavigation
import com.codegrid.app.ui.AppViewModel
import com.codegrid.app.ui.theme.CodeGridTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: AppViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val glassTransparency by viewModel.glassTransparency.collectAsStateWithLifecycle()
            CodeGridTheme(
                mode = themeMode,
                glassTransparency = glassTransparency
            ) {
                AppNavigation(viewModel = viewModel)
            }
        }
    }
}
