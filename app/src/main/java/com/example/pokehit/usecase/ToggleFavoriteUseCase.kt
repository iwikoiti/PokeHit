package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.repository.PokemonRepository
import javax.inject.Inject

interface IToggleFavoriteUseCase {
    suspend operator fun invoke(pokemonId: Int): ApiResult<Unit>
}

class ToggleFavoriteUseCase @Inject constructor(
    private val repository: PokemonRepository
) : IToggleFavoriteUseCase {
    override suspend fun invoke(pokemonId: Int): ApiResult<Unit> =
        if (repository.isFavorite(pokemonId)) {
            repository.removeFromFavorites(pokemonId)
        } else {
            repository.addToFavorites(pokemonId)
        }
}

interface IRemoveFavoriteUseCase {
    suspend operator fun invoke(pokemonId: Int): ApiResult<Unit>
}

class RemoveFavoriteUseCase @Inject constructor(
    private val repository: PokemonRepository
) : IRemoveFavoriteUseCase {
    override suspend fun invoke(pokemonId: Int): ApiResult<Unit> =
        repository.removeFromFavorites(pokemonId)
}