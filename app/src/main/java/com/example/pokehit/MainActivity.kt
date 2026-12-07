package com.example.pokehit

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pokehit.screens.AppNavigation
import com.example.pokehit.repository.ThemeMode
import com.example.pokehit.ui.theme.PokeHitTheme
import com.example.pokehit.viewmodel.MainViewModel
import com.example.pokehit.viewmodel.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /**
     * id покемона, которого нужно открыть по клику на виджете.
     * Живёт в Activity, а не в Intent: после навигации сбрасывается в null,
     * чтобы повторный вход в приложение не открывал тот же экран.
     */
    private val pendingPokemonId = MutableStateFlow<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // При пересоздании (поворот экрана) extra уже обработан,
        // иначе экран деталей открывался бы заново.
        if (savedInstanceState == null) {
            consumePokemonId(intent)
        }

        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            SystemBarsAppearance(darkTheme = darkTheme)

            PokeHitTheme(darkTheme = darkTheme) {
                val mainViewModel: MainViewModel = hiltViewModel()
                val initialPokemonId by pendingPokemonId.collectAsStateWithLifecycle()

                AppNavigation(
                    mainViewModel = mainViewModel,
                    settingsViewModel = settingsViewModel,
                    initialPokemonId = initialPokemonId,
                    onInitialPokemonHandled = { pendingPokemonId.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumePokemonId(intent)
    }

    /** Достаёт id из Intent один раз и убирает extra, чтобы он не «залипал». */
    private fun consumePokemonId(intent: Intent?) {
        val id = intent?.getIntExtra(EXTRA_POKEMON_ID, INVALID_POKEMON_ID)
            ?: INVALID_POKEMON_ID
        if (id <= 0) return
        pendingPokemonId.value = id
        intent?.removeExtra(EXTRA_POKEMON_ID)
    }

    companion object {
        /** Extra для открытия экрана конкретного покемона (используется виджетом). */
        const val EXTRA_POKEMON_ID = "extra_pokemon_id"

        private const val INVALID_POKEMON_ID = -1
    }
}

/**
 * Иконки в статус-баре и панели навигации должны быть тёмными на светлой теме
 * и светлыми на тёмной. enableEdgeToEdge() выставляет это один раз при старте,
 * а при переключении темы в настройках нужно обновить вручную.
 */
@Composable
private fun SystemBarsAppearance(darkTheme: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return

    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
}
