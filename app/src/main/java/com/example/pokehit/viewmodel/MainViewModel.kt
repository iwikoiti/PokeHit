package com.example.pokehit.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pokehit.MainUseCases
import com.example.pokehit.api.ApiResult
import com.example.pokehit.mvi.MainIntent
import com.example.pokehit.mvi.MainState
import com.example.pokehit.screens.component.userMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val useCases: MainUseCases
) : ViewModel() {

    companion object {
        private const val PAGE_SIZE = 50
    }

    private val _state = MutableStateFlow(MainState())
    val state: StateFlow<MainState> = _state.asStateFlow()

    private val _intent = MutableSharedFlow<MainIntent>()

    init {
        collectIntents()
        observeFavorites()
        loadPokemons()
    }

    fun sendIntent(intent: MainIntent) {
        viewModelScope.launch { _intent.emit(intent) }
    }

    private fun collectIntents() {
        viewModelScope.launch {
            _intent.collect { intent ->
                when (intent) {
                    is MainIntent.LoadPokemons -> loadPokemons()
                    is MainIntent.LoadNextPage -> loadNextPage()
                    is MainIntent.ToggleFavorite -> toggleFavorite(intent.pokemonId)
                    is MainIntent.UpdateSearchQuery -> updateSearchQuery(intent.query)
                    is MainIntent.UpdateSelectedTypes -> updateSelectedTypes(intent.types)
                    is MainIntent.ResetFilters -> resetFilters()
                    is MainIntent.Refresh -> refresh()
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

    private fun loadPokemons() {
        if (_state.value.isLoading) return
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = useCases.loadPokemonPage(PAGE_SIZE, 0)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            allPokemons = result.data,
                            isLoading = false,
                            currentPage = 1,
                            totalLoaded = result.data.size,
                            hasMorePages = result.data.size == PAGE_SIZE
                        )
                    }
                    applyFilters()
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(isLoading = false, error = userMessage(result.exception)) }
                    Log.e("MainViewModel", "loadPokemons failed", result.exception)
                }
            }
        }
    }

    private fun loadNextPage() {
        val current = _state.value
        if (current.isLoadingMore || !current.hasMorePages || current.isLoading) return

        viewModelScope.launch {
            _state.update { it.copy(isLoadingMore = true) }
            val nextPage = current.currentPage + 1
            val offset = (nextPage - 1) * PAGE_SIZE

            when (val result = useCases.loadPokemonPage(PAGE_SIZE, offset)) {
                is ApiResult.Success -> {
                    if (result.data.isEmpty()) {
                        _state.update { it.copy(isLoadingMore = false, hasMorePages = false) }
                    } else {
                        _state.update {
                            it.copy(
                                allPokemons = it.allPokemons + result.data,
                                isLoadingMore = false,
                                currentPage = nextPage,
                                totalLoaded = it.allPokemons.size + result.data.size,
                                hasMorePages = result.data.size == PAGE_SIZE
                            )
                        }
                        applyFilters()
                    }
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(isLoadingMore = false, error = result.message) }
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
        applyFilters()   // серверный поиск — отдельный шаг
    }

    private fun updateSelectedTypes(types: Set<String>) {
        _state.update { it.copy(selectedTypes = types) }
        applyFilters()
    }

    private fun resetFilters() {
        _state.update { it.copy(searchQuery = "", selectedTypes = emptySet()) }
        applyFilters()
    }

    private fun refresh() {
        viewModelScope.launch {
            useCases.clearCache()
            loadPokemons()
        }
    }

    private fun applyFilters() {
        val s = _state.value
        var result = s.allPokemons
        if (s.searchQuery.isNotBlank()) {
            val q = s.searchQuery.lowercase()
            result = result.filter { it.name.contains(q) }
        }
        if (s.selectedTypes.isNotEmpty()) {
            result = result.filter { p -> p.types.any { it in s.selectedTypes } }  // OR — починим позже
        }
        _state.update { it.copy(filteredPokemons = result) }
    }
}