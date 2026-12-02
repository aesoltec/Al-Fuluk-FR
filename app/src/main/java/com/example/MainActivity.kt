package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.AlFulukApp
import com.example.ui.theme.AlFulukTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check before UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge and render UI
        enableEdgeToEdge()
        setContent {
            AlFulukTheme {
                AlFulukApp()
            }
        }
    }
}
