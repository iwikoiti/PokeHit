package com.example.pokehit.usecase

import com.example.pokehit.repository.PokemonRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

interface IObserveFavoriteIdsUseCase {
    operator fun invoke(): Flow<Set<Int>>
}

class ObserveFavoriteIdsUseCase @Inject constructor(
    private val repository: PokemonRepository
) : IObserveFavoriteIdsUseCase {
    override fun invoke(): Flow<Set<Int>> = repository.getFavoritesFlow()
}