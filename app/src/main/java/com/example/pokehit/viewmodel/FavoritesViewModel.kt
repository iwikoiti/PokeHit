package com.example.pokehit.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pokehit.api.ApiResult
import com.example.pokehit.mvi.FavoritesIntent
import com.example.pokehit.mvi.FavoritesState
import com.example.pokehit.FavoritesUseCases
import com.example.pokehit.screens.component.userMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FavoritesViewModel(
    private val useCases: FavoritesUseCases
) : ViewModel() {

    private val _state = MutableStateFlow(FavoritesState())
    val state = _state.asStateFlow()

    private val _intent = MutableSharedFlow<FavoritesIntent>()

    init {
        collectIntents()
        observeFavorites()
    }

    fun sendIntent(intent: FavoritesIntent) {
        viewModelScope.launch { _intent.emit(intent) }
    }

    private fun collectIntents() {
        viewModelScope.launch {
            _intent.collect { intent ->
                when (intent) {
                    is FavoritesIntent.LoadFavorites -> loadFavorites()
                    is FavoritesIntent.ToggleFavorite -> toggleFavorite(intent.pokemonId)
                    is FavoritesIntent.RemoveFromFavorites -> removeFromFavorites(intent.pokemonId) // в избранном всегда remove
                    is FavoritesIntent.Refresh -> loadFavorites()
                }
            }
        }
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            useCases.observeFavoriteIds()
                .distinctUntilChanged()
                .collect { ids ->
                    _state.update { it.copy(favoriteIds = ids) }
                    loadFavorites()   // пока полная перезагрузка — почистим на шаге багов
                }
        }
    }

    private fun loadFavorites() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = useCases.loadFavoritePokemons()) {
                is ApiResult.Success -> _state.update {
                    it.copy(favorites = result.data, isLoading = false)
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(isLoading = false, error = userMessage(result.exception)) }
                    Log.e("FavoritesViewModel", "loadFavorites failed", result.exception)
                }
            }
        }
    }

    private fun toggleFavorite(pokemonId: Int) {
        viewModelScope.launch {
            useCases.toggleFavorite(pokemonId)
        }
    }

    private fun removeFromFavorites(pokemonId: Int) {
        viewModelScope.launch {
            when (val result = useCases.removeFavorite(pokemonId)) {
                is ApiResult.Success -> {
                    // Room Flow сам уберёт id; список обновится в observeFavorites
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(error = userMessage(result.exception)) }
                    Log.e("FavoritesViewModel", "removeFromFavorites failed for $pokemonId", result.exception)
                }
            }
        }
    }
}