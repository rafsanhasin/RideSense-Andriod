package com.example.ridesense

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.ridesense.ui.navigation.RideSenseNavGraph
import com.example.ridesense.ui.theme.RideSenseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RideSenseTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    RideSenseNavGraph()
                }
            }
        }
    }
}
