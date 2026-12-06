package com.example.pokehit.screens.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.pokehit.model.toPokemonDisplayName
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pokehit.ui.theme.TypeColors

@Composable
fun TypeChip(
    type: String,
    modifier: Modifier = Modifier
) {
    val typeName = type.toPokemonDisplayName()
    val backgroundColor = TypeColors.getColor(type)

    Text(
        text = typeName,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = TypeColors.getTextColor(type),
        modifier = modifier
            .background(
                color = backgroundColor,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}