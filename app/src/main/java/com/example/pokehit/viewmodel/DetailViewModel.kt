package com.example.pokehit.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pokehit.DetailUseCases
import com.example.pokehit.api.ApiResult
import com.example.pokehit.mvi.DetailIntent
import com.example.pokehit.mvi.DetailState
import com.example.pokehit.screens.component.userMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DetailViewModel(
    private val useCases: DetailUseCases
) : ViewModel() {

    private val _state = MutableStateFlow(DetailState())
    val state: StateFlow<DetailState> = _state.asStateFlow()

    private val _intent = MutableSharedFlow<DetailIntent>()

    init { collectIntents() }

    fun sendIntent(intent: DetailIntent) {
        viewModelScope.launch { _intent.emit(intent) }
    }

    private fun collectIntents() {
        viewModelScope.launch {
            _intent.collect { intent ->
                when (intent) {
                    is DetailIntent.LoadPokemon -> loadPokemon(intent.pokemonId)
                    is DetailIntent.ToggleFavorite -> toggleFavorite(intent.pokemonId)
                }
            }
        }
    }

    private fun loadPokemon(pokemonId: Int) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val isFavorite = useCases.isFavorite(pokemonId)
            when (val result = useCases.loadPokemonDetails(pokemonId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(pokemon = result.data, isFavorite = isFavorite, isLoading = false)
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(isLoading = false, error = userMessage(result.exception)) }
                    Log.e("DetailViewModel", "loadPokemon failed", result.exception)
                }
            }
        }
    }

    private fun toggleFavorite(pokemonId: Int) {
        viewModelScope.launch {
            when (val result = useCases.toggleFavorite(pokemonId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isFavorite = !it.isFavorite) }
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(error = "Не удалось обновить избранное: ${result.message}") }
                    Log.e("DetailViewModel", "toggleFavorite failed for $pokemonId", result.exception)
                }
            }
        }
    }
}