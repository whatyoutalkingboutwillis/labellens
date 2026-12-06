package com.raidel.labellens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.raidel.labellens.ui.LabelLensApp
import com.raidel.labellens.ui.theme.LabelLensTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LabelLensTheme {
                LabelLensApp()
            }
        }
    }
}
