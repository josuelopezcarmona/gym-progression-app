package com.gymprogression.recorder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.gymprogression.recorder.ui.GymProgressionApp
import com.gymprogression.recorder.ui.theme.GymProgressionTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GymProgressionTheme {
                GymProgressionApp()
            }
        }
    }
}
