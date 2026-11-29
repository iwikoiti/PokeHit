package com.example.pokehit.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pokehit.mvi.FavoritesIntent
import com.example.pokehit.mvi.FavoritesState
import com.example.pokehit.screens.component.ErrorMessage
import com.example.pokehit.screens.component.PokemonItem
import com.example.pokehit.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    state: FavoritesState,
    onIntent: (FavoritesIntent) -> Unit,
    onPokemonClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // Заголовок
        Text(
            text = stringResource(R.string.nav_favorites),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(16.dp)
        )

        // Контент
        when {
            state.isLoading && state.favorites.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            state.error != null && state.favorites.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ErrorMessage(
                        error = state.error,
                        onRetry = { onIntent(FavoritesIntent.Refresh) }
                    )
                }
            }

            state.favorites.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.no_favorites),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                LazyColumn {
                    items(
                        items = state.favorites,
                        key = { it.basicInfo.id }
                    ) { pokemon ->
                        PokemonItem(
                            pokemon = pokemon.basicInfo,
                            isFavorite = true,
                            onToggleFavorite = {
                                onIntent(FavoritesIntent.RemoveFromFavorites(pokemon.basicInfo.id))
                            },
                            onClick = {
                                onPokemonClick(pokemon.basicInfo.id)
                            }
                        )
                    }
                }
            }
        }
    }
}