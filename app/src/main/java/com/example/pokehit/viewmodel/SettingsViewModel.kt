package com.example.pokehit.viewmodel

import androidx.lifecycle.ViewModel
import com.example.pokehit.settings.AppSettings
import com.example.pokehit.settings.SettingsRepository
import com.example.pokehit.settings.ThemeMode
import com.example.pokehit.settings.WidgetContentMode
import com.example.pokehit.settings.WidgetUpdateInterval
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings

    fun setThemeMode(mode: ThemeMode) = settingsRepository.setThemeMode(mode)

    fun setWidgetContentMode(mode: WidgetContentMode) =
        settingsRepository.setWidgetContentMode(mode)

    fun setWidgetUpdateInterval(interval: WidgetUpdateInterval) =
        settingsRepository.setWidgetUpdateInterval(interval)
}
