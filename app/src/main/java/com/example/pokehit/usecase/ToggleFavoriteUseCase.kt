package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.repository.PokemonRepository

interface IToggleFavoriteUseCase {
    suspend operator fun invoke(pokemonId: Int): ApiResult<Unit>
}

class ToggleFavoriteUseCase(
    private val repository: PokemonRepository
) : IToggleFavoriteUseCase {
    override suspend fun invoke(pokemonId: Int): ApiResult<Unit> =
        if (repository.isFavorite(pokemonId)) {
            repository.removeFromFavorites(pokemonId)
        } else {
            repository.addToFavorites(pokemonId)
        }
}