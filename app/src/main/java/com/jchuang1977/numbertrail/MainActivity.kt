package com.jchuang1977.numbertrail

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jchuang1977.numbertrail.ui.navigation.NumberTrailApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as NumberTrailApplication).container
        setContent {
            NumberTrailApp(container = container)
        }
    }
}
