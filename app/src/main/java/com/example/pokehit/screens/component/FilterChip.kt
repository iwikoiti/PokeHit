package com.example.pokehit.screens.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.pokehit.ui.theme.TypeColors
import com.example.pokehit.model.toPokemonDisplayName

@Composable
fun TypeFilterChip(
    type: String,
    isSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val typeColor = TypeColors.getColor(type)

    FilterChip(
        onClick = onToggle,
        label = {
            Text(
                text = type.toPokemonDisplayName(),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            )
        },
        selected = isSelected,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = typeColor.copy(alpha = 0.20f),
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = typeColor,
            selectedLabelColor = TypeColors.getTextColor(type)
        ),
        modifier = modifier
    )
}