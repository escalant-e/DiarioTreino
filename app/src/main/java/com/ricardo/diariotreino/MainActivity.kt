package com.ricardo.diariotreino

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ricardo.diariotreino.ui.App
import com.ricardo.diariotreino.ui.theme.DiarioTreinoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DiarioTreinoTheme {
                App()
            }
        }
    }
}
