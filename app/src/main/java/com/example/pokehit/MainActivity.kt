package com.example.pokehit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.pokehit.screens.AppNavigation
import com.example.pokehit.ui.theme.PokeHitTheme
import com.example.pokehit.viewmodel.MainViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            PokeHitTheme {
                val mainViewModel: MainViewModel = hiltViewModel()
                AppNavigation(mainViewModel = mainViewModel)
            }
        }
    }
}
