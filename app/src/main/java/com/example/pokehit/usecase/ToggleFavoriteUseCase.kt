package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.repository.PokemonRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

interface IToggleFavoriteUseCase {
    suspend operator fun invoke(pokemonId: Int): ApiResult<Unit>
}

class ToggleFavoriteUseCase @Inject constructor(
    private val repository: PokemonRepository
) : IToggleFavoriteUseCase {

    private val mutex = Mutex()

    override suspend fun invoke(pokemonId: Int): ApiResult<Unit> {
        if (pokemonId <= 0) {
            return ApiResult.Error(IllegalArgumentException("Invalid pokemon id: $pokemonId"))
        }

        return mutex.withLock {
            if (repository.isFavorite(pokemonId)) {
                repository.removeFromFavorites(pokemonId)
            } else {
                repository.addToFavorites(pokemonId)
            }
        }
    }
}

interface IRemoveFavoriteUseCase {
    suspend operator fun invoke(pokemonId: Int): ApiResult<Unit>
}

class RemoveFavoriteUseCase @Inject constructor(
    private val repository: PokemonRepository
) : IRemoveFavoriteUseCase {

    override suspend fun invoke(pokemonId: Int): ApiResult<Unit> =
        if (pokemonId <= 0) {
            ApiResult.Error(IllegalArgumentException("Invalid pokemon id: $pokemonId"))
        } else {
            repository.removeFromFavorites(pokemonId)
        }
}
