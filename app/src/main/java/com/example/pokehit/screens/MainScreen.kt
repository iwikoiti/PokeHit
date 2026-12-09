package com.example.pokehit.screens

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pokehit.R
import com.example.pokehit.mvi.MainIntent
import com.example.pokehit.mvi.MainState
import com.example.pokehit.screens.component.ErrorMessage
import com.example.pokehit.screens.component.InlineErrorMessage
import com.example.pokehit.screens.component.PokemonItem
import com.example.pokehit.screens.component.SearchBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: MainState,
    onIntent: (MainIntent) -> Unit,
    onPokemonClick: (Int) -> Unit,
    onFilterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    // В горизонтальном поиск скрыт в иконку рядом с фильтром
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            searchFocusRequester.requestFocus()
        }
    }

    // Подпись фильтров: нужна, чтобы отличить реальное изменение условий
    // от возврата на вкладку. Раньше эффект запускался при каждом
    // восстановлении экрана и сбрасывал прокрутку наверх.
    val filterSignature = buildString {
        append(state.searchQuery)
        append('|')
        append(state.selectedTypes.sorted().joinToString(","))
        append('|')
        append(
            state.statFilters.entries
                .sortedBy { it.key.ordinal }
                .joinToString(",") { "${it.key.name}:${it.value.first}-${it.value.last}" }
        )
    }
    var previousFilterSignature by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingScrollToTop by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(filterSignature) {
        val previous = previousFilterSignature
        previousFilterSignature = filterSignature
        if (previous != null && previous != filterSignature) {
            pendingScrollToTop = true
        }
    }

    // Ждём, пока новый отфильтрованный список появится, и только тогда
    // переводим прокрутку в начало.
    LaunchedEffect(pendingScrollToTop, state.filteredPokemons.isNotEmpty()) {
        if (pendingScrollToTop && state.filteredPokemons.isNotEmpty()) {
            listState.scrollToItem(0)
            pendingScrollToTop = false
        }
    }

    val shouldLoadMore by remember(
        state.filteredPokemons.size,
        state.isLoading,
        state.isLoadingMore,
        state.hasMorePages
    ) {
        derivedStateOf {
            val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()
                ?: return@derivedStateOf false
            val size = state.filteredPokemons.size

            size > 0 &&
                    lastVisibleItem.index >= size - 3 &&
                    !state.isLoading &&
                    !state.isLoadingMore &&
                    state.hasMorePages
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onIntent(MainIntent.LoadNextPage)
        }
    }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSearchExpanded) {
                    SearchBar(
                        query = state.searchQuery,
                        onQueryChange = { query ->
                            onIntent(MainIntent.UpdateSearchQuery(query))
                        },
                        onClear = {
                            onIntent(MainIntent.UpdateSearchQuery(""))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(searchFocusRequester)
                    )

                    IconButton(
                        onClick = {
                            isSearchExpanded = false
                            focusManager.clearFocus()
                        }
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.outline_close_24),
                            contentDescription = stringResource(R.string.close_search)
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(onClick = { isSearchExpanded = true }) {
                        Icon(
                            painter = painterResource(id = R.drawable.outline_content_paste_search_24),
                            contentDescription = stringResource(R.string.search)
                        )
                    }
                }

                IconButton(
                    onClick = onFilterClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.outline_filter_alt_24),
                        contentDescription = stringResource(R.string.filter),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = onFilterClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.outline_filter_alt_24),
                        contentDescription = stringResource(R.string.filter),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            SearchBar(
                query = state.searchQuery,
                onQueryChange = { query ->
                    onIntent(MainIntent.UpdateSearchQuery(query))
                },
                onClear = {
                    onIntent(MainIntent.UpdateSearchQuery(""))
                }
            )
        }

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onIntent(MainIntent.Refresh) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                state.showProgress -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.error != null && state.filteredPokemons.isEmpty() -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Box(
                                modifier = Modifier.fillParentMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                ErrorMessage(
                                    error = state.error,
                                    onRetry = { onIntent(MainIntent.Refresh) }
                                )
                            }
                        }
                    }
                }

                state.filteredPokemons.isEmpty() -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Box(
                                modifier = Modifier.fillParentMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(
                                        if (state.searchQuery.isNotBlank() ||
                                            state.selectedTypes.isNotEmpty() ||
                                            state.statFilters.isNotEmpty()
                                        ) {
                                            R.string.nothing_found
                                        } else {
                                            R.string.no_pokemons
                                        }
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                else -> {
                    val errorMessage = state.error

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (errorMessage != null) {
                            item(key = "error_banner") {
                                InlineErrorMessage(
                                    error = errorMessage,
                                    onRetry = {
                                        onIntent(
                                            if (state.hasMorePages) MainIntent.LoadNextPage
                                            else MainIntent.Refresh
                                        )
                                    }
                                )
                            }
                        }

                        items(
                            items = state.filteredPokemons,
                            key = { it.id }
                        ) { pokemon ->
                            PokemonItem(
                                pokemon = pokemon,
                                isFavorite = state.favorites.contains(pokemon.id),
                                onToggleFavorite = {
                                    onIntent(MainIntent.ToggleFavorite(pokemon.id))
                                },
                                onClick = {
                                    onPokemonClick(pokemon.id)
                                }
                            )
                        }

                        if (state.isLoadingMore) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
