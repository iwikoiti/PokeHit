package com.example.pokehit.usecase

import com.example.pokehit.repository.PokemonRepository
import kotlinx.coroutines.flow.Flow

interface IObserveFavoriteIdsUseCase {
    operator fun invoke(): Flow<Set<Int>>
}

class ObserveFavoriteIdsUseCase(
    private val repository: PokemonRepository
) : IObserveFavoriteIdsUseCase {
    override fun invoke(): Flow<Set<Int>> = repository.getFavoritesFlow()
}