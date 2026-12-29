package com.alumcut.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.alumcut.app.ui.navigation.AlumCutNavHost
import com.alumcut.app.ui.theme.AlumCutTheme
import com.alumcut.app.ui.viewmodel.AlumCutViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: AlumCutViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AlumCutTheme {
                AlumCutNavHost(viewModel = viewModel)
            }
        }
    }
}
