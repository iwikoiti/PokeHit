package com.example.pokehit.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pokehit.MainUseCases
import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.StatFilters
import com.example.pokehit.mvi.MainIntent
import com.example.pokehit.mvi.MainState
import com.example.pokehit.screens.component.userMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val useCases: MainUseCases
) : ViewModel() {

    companion object {
        private const val PAGE_SIZE = 50
        private const val SEARCH_DEBOUNCE_MS = 300L
    }

    private val _state = MutableStateFlow(MainState())
    val state: StateFlow<MainState> = _state.asStateFlow()

    private val _intent = MutableSharedFlow<MainIntent>()
    private var firstPageJob: Job? = null
    private var nextPageJob: Job? = null
    private var searchJob: Job? = null

    init {
        collectIntents()
        observeFavorites()
        loadFirstPage()
    }

    fun sendIntent(intent: MainIntent) {
        viewModelScope.launch { _intent.emit(intent) }
    }

    private fun collectIntents() {
        viewModelScope.launch {
            _intent.collect { intent ->
                when (intent) {
                    is MainIntent.LoadPokemons -> loadFirstPage()
                    is MainIntent.LoadNextPage -> loadNextPage()
                    is MainIntent.ToggleFavorite -> toggleFavorite(intent.pokemonId)
                    is MainIntent.UpdateSearchQuery -> updateSearchQuery(intent.query)
                    is MainIntent.UpdateSelectedTypes -> updateSelectedTypes(intent.types)
                    is MainIntent.ApplyStatFilters -> applyStatFilters(intent.filters)
                    is MainIntent.ResetFilters -> resetFilters()
                    is MainIntent.Refresh -> refresh()
                    is MainIntent.OpenFilterSheet -> _state.update { it.copy(showFilterSheet = true) }
                    is MainIntent.CloseFilterSheet -> _state.update { it.copy(showFilterSheet = false) }
                }
            }
        }
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            useCases.observeFavoriteIds().collect { ids ->
                _state.update { it.copy(favorites = ids) }
            }
        }
    }

    private fun loadFirstPage(isRefresh: Boolean = false) {
        firstPageJob?.cancel()
        nextPageJob?.cancel()

        firstPageJob = viewModelScope.launch {
            _state.update {
                if (isRefresh) {
                    it.copy(isRefreshing = true, error = null)
                } else {
                    it.copy(
                        isLoading = true,
                        isLoadingMore = false,
                        isRefreshing = false,
                        error = null,
                        currentPage = 0,
                        hasMorePages = true,
                        allPokemons = emptyList(),
                        filteredPokemons = emptyList()
                    )
                }
            }

            if (isRefresh) {
                useCases.clearCache()
            }

            val current = _state.value
            when (
                val result = useCases.loadPokemonPage(
                    limit = PAGE_SIZE,
                    offset = 0,
                    query = current.searchQuery,
                    types = current.selectedTypes,
                    filters = current.statFilters
                )
            ) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            allPokemons = result.data.items,
                            filteredPokemons = result.data.items,
                            isLoading = false,
                            isRefreshing = false,
                            currentPage = 1,
                            totalLoaded = result.data.items.size,
                            hasMorePages = result.data.hasMore
                        )
                    }
                }

                is ApiResult.Error -> {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = userMessage(result.exception)
                        )
                    }
                    Log.e("MainViewModel", "loadFirstPage failed", result.exception)
                }
            }
        }
    }


    private fun loadNextPage() {
        val current = _state.value
        if (current.isLoading || current.isLoadingMore || !current.hasMorePages) return

        val query = current.searchQuery
        val types = current.selectedTypes
        val filters = current.statFilters
        val offset = current.currentPage * PAGE_SIZE

        // ставим флаг до запуска корутины, иначе два быстрых вызова
        // успеют пройти проверку и загрузят одну и ту же страницу дважды.
        _state.update { it.copy(isLoadingMore = true, error = null) }

        nextPageJob?.cancel()
        nextPageJob = viewModelScope.launch {
            when (
                val result = useCases.loadPokemonPage(
                    limit = PAGE_SIZE,
                    offset = offset,
                    query = query,
                    types = types,
                    filters = filters
                )
            ) {
                is ApiResult.Success -> {
                    if (result.data.items.isEmpty()) {
                        _state.update {
                            it.copy(isLoadingMore = false, hasMorePages = false)
                        }
                    } else {
                        _state.update {
                            it.copy(
                                allPokemons = it.allPokemons + result.data.items,
                                filteredPokemons = it.filteredPokemons + result.data.items,
                                isLoadingMore = false,
                                currentPage = it.currentPage + 1,
                                totalLoaded = it.totalLoaded + result.data.items.size,
                                hasMorePages = result.data.hasMore
                            )
                        }
                    }
                }

                is ApiResult.Error -> {
                    _state.update {
                        it.copy(
                            isLoadingMore = false,
                            error = userMessage(result.exception)
                        )
                    }
                    Log.e("MainViewModel", "loadNextPage failed", result.exception)
                }
            }
        }
    }

    private fun toggleFavorite(pokemonId: Int) {
        viewModelScope.launch {
            when (val result = useCases.toggleFavorite(pokemonId)) {
                is ApiResult.Success -> {
                    // Room эмитит → observeFavoriteIds обновит state
                    // В DetailViewModel — вручную обновить флаг
                }
                is ApiResult.Error -> {
                    Log.e("MainViewModel", "toggleFavorite failed for $pokemonId", result.exception)
                }
            }
        }
    }

    private fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            loadFirstPage()
        }
    }

    private fun updateSelectedTypes(types: Set<String>) {
        _state.update { it.copy(selectedTypes = types) }

        // Фильтр применяется сразу при каждом тапе по чипу.
        searchJob?.cancel()
        loadFirstPage()
    }

    private fun applyStatFilters(filters: StatFilters) {
        // Полный диапазон означает «без ограничения», поэтому не храним его.
        val active = filters.filter { (field, range) -> range != field.fullRange }

        searchJob?.cancel()
        _state.update {
            it.copy(statFilters = active, showFilterSheet = false)
        }
        loadFirstPage()
    }

    private fun resetFilters() {
        searchJob?.cancel()
        _state.update {
            it.copy(
                searchQuery = "",
                selectedTypes = emptySet(),
                statFilters = emptyMap()
            )
        }
        loadFirstPage()
    }

    private fun refresh() {
        searchJob?.cancel()
        loadFirstPage(isRefresh = true)
    }
}