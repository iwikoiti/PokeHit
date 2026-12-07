package com.example.pokehit.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pokehit.R
import com.example.pokehit.repository.AppSettings
import com.example.pokehit.repository.ThemeMode
import com.example.pokehit.repository.WidgetContentMode
import com.example.pokehit.repository.WidgetUpdateInterval

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onWidgetModeChange: (WidgetContentMode) -> Unit,
    onWidgetIntervalChange: (WidgetUpdateInterval) -> Unit,
    onUpdateWidget: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.nav_settings),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.settings_theme),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_theme_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OptionGroup(
            options = listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark
            ),
            selected = settings.themeMode,
            onSelect = onThemeModeChange
        )

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.settings_widget),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_widget_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OptionGroup(
            options = listOf(
                WidgetContentMode.RANDOM to R.string.widget_mode_random,
                WidgetContentMode.FAVORITES to R.string.widget_mode_favorites
            ),
            selected = settings.widgetContentMode,
            onSelect = onWidgetModeChange
        )

        if (settings.widgetContentMode == WidgetContentMode.FAVORITES) {
            Text(
                text = stringResource(R.string.settings_widget_favorites_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.settings_widget_interval),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        OptionGroup(
            options = listOf(
                WidgetUpdateInterval.NONE to R.string.widget_interval_none,
                WidgetUpdateInterval.TEN_MINUTES to R.string.widget_interval_10_min,
                WidgetUpdateInterval.THIRTY_MINUTES to R.string.widget_interval_30_min,
                WidgetUpdateInterval.ONE_HOUR to R.string.widget_interval_1_hour,
                WidgetUpdateInterval.ONE_DAY to R.string.widget_interval_1_day
            ),
            selected = settings.widgetUpdateInterval,
            onSelect = onWidgetIntervalChange
        )

        Spacer(Modifier.height(12.dp))

        OutlinedButton(onClick = onUpdateWidget) {
            Icon(
                painter = painterResource(R.drawable.baseline_autorenew_24),
                contentDescription = null
            )
            Spacer(Modifier.width(8.dp))
            Text(text = stringResource(R.string.settings_widget_update))
        }
    }
}

/**
 * Вертикальный список вариантов с радиокнопками — стандартный вид настроек
 * и не разъезжается на узких экранах, в отличие от ряда чипов.
 */
@Composable
private fun <T> OptionGroup(
    options: List<Pair<T, Int>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .selectableGroup()
    ) {
        options.forEach { (value, labelRes) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = value == selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(value) }
                    )
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                RadioButton(
                    selected = value == selected,
                    onClick = null
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}
