package com.example.pokehit.screens.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pokehit.R
import com.example.pokehit.model.StatField
import com.example.pokehit.model.StatFilters
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBottomSheet(
    availableTypes: List<String>,
    selectedTypes: Set<String>,
    statFilters: StatFilters,
    onTypeToggle: (String) -> Unit,
    onApplyStatFilters: (StatFilters) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Черновик диапазонов применяется по кнопке «Применить», чтобы каждое
    // движение ползунка не запускало загрузку каталога.
    var draftFilters by remember(statFilters) { mutableStateOf(statFilters) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // Панель не должна уезжать, пока пользователь тянет ползунок.
        // Закрыть её можно крестиком, тапом по фону, кнопкой «Назад»
        // или кнопкой «Применить».
        sheetGesturesEnabled = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.filter_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )

                if (selectedTypes.isNotEmpty() || draftFilters.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            draftFilters = emptyMap()
                            onClearAll()
                        }
                    ) {
                        Text(stringResource(R.string.filter_reset_all))
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(id = R.drawable.outline_close_24),
                        contentDescription = stringResource(R.string.close)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                item {
                    Text(
                        text = stringResource(R.string.filter_types),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Чипы типов делят ширину экрана на равные колонки.
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableTypes.chunked(TYPE_COLUMNS).forEach { rowTypes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowTypes.forEach { type ->
                                    TypeFilterChip(
                                        type = type,
                                        isSelected = selectedTypes.contains(type),
                                        onToggle = { onTypeToggle(type) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(TYPE_COLUMNS - rowTypes.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = stringResource(R.string.filter_stats),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                items(StatField.entries) { field ->
                    StatRangeRow(
                        field = field,
                        range = draftFilters[field] ?: field.fullRange,
                        onRangeChange = { range ->
                            draftFilters = draftFilters.toMutableMap().apply {
                                // Полный диапазон — это «без ограничения».
                                if (range == field.fullRange) remove(field) else put(field, range)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = { onApplyStatFilters(draftFilters) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.filter_apply))
            }
        }
    }
}

@Composable
private fun StatRangeRow(
    field: StatField,
    range: IntRange,
    onRangeChange: (IntRange) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(field.titleRes()),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = formatRange(field, range),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        RangeSlider(
            value = range.first.toFloat()..range.last.toFloat(),
            onValueChange = { values ->
                val start = values.start.roundToInt().coerceIn(field.minValue, field.maxValue)
                val end = values.endInclusive.roundToInt().coerceIn(field.minValue, field.maxValue)
                val normalized = minOf(start, end)..maxOf(start, end)
                if (normalized != range) onRangeChange(normalized)
            },
            valueRange = field.minValue.toFloat()..field.maxValue.toFloat()
        )
    }
}

private fun formatRange(field: StatField, range: IntRange): String {
    val locale = Locale.getDefault()
    return when (field) {
        StatField.HEIGHT -> String.format(
            locale, "%.1f–%.1f м", range.first / 10.0, range.last / 10.0
        )

        StatField.WEIGHT -> String.format(
            locale, "%.1f–%.1f кг", range.first / 10.0, range.last / 10.0
        )

        else -> "${range.first}–${range.last}"
    }
}

private const val TYPE_COLUMNS = 3

@StringRes
private fun StatField.titleRes(): Int = when (this) {
    StatField.HEIGHT -> R.string.height
    StatField.WEIGHT -> R.string.weight
    StatField.BASE_EXPERIENCE -> R.string.base_experience
    StatField.HP -> R.string.stat_hp
    StatField.ATTACK -> R.string.stat_attack
    StatField.DEFENSE -> R.string.stat_defense
    StatField.SPECIAL_ATTACK -> R.string.stat_special_attack
    StatField.SPECIAL_DEFENSE -> R.string.stat_special_defense
    StatField.SPEED -> R.string.stat_speed
}
