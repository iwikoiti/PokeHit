package com.example.pokehit.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.pokehit.widget.PokemonWidgetProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Тема приложения: как в системе, принудительно светлая или принудительно тёмная. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/** Что показывать в виджете: случайного покемона или случайного из избранного. */
enum class WidgetContentMode {
    RANDOM,
    FAVORITES
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val widgetContentMode: WidgetContentMode = WidgetContentMode.RANDOM
)

/**
 * Единственное место, где хранятся пользовательские настройки.
 *
 * Выбран SharedPreferences, а не DataStore, по двум причинам:
 * значение нужно синхронно в [PokemonWidgetProvider] (вне Compose),
 * и это не добавляет новых зависимостей в проект.
 */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        if (mode == _settings.value.themeMode) return
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setWidgetContentMode(mode: WidgetContentMode) {
        if (mode == _settings.value.widgetContentMode) return
        prefs.edit { putString(KEY_WIDGET_MODE, mode.name) }
        _settings.value = _settings.value.copy(widgetContentMode = mode)
        // чтобы виджет сразу перерисовался под новый режим
        PokemonWidgetProvider.requestUpdate(context)
    }

    private fun readSettings(): AppSettings = AppSettings(
        themeMode = prefs.getString(KEY_THEME_MODE, null)
            ?.let { stored -> ThemeMode.entries.firstOrNull { it.name == stored } }
            ?: ThemeMode.SYSTEM,
        widgetContentMode = prefs.getString(KEY_WIDGET_MODE, null)
            ?.let { stored -> WidgetContentMode.entries.firstOrNull { it.name == stored } }
            ?: WidgetContentMode.RANDOM
    )

    private companion object {
        const val PREFS_NAME = "pokehit_settings"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_WIDGET_MODE = "widget_mode"
    }
}
