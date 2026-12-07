package com.splitall.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.splitall.app.ui.navigation.SplitAllNavHost
import com.splitall.app.ui.theme.SplitAllTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SplitAllApp).container
        setContent {
            val themeMode by container.settings.themeMode.collectAsState()
            SplitAllTheme(themeMode = themeMode) {
                SplitAllNavHost(container = container)
            }
        }
    }
}
