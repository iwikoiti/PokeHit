package com.example.pokehit.usecase

import com.example.pokehit.repository.PokemonRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

interface IObserveFavoriteIdsUseCase {
    operator fun invoke(): Flow<Set<Int>>
}

class ObserveFavoriteIdsUseCase @Inject constructor(
    private val repository: PokemonRepository
) : IObserveFavoriteIdsUseCase {

    override fun invoke(): Flow<Set<Int>> =
        repository.getFavoritesFlow()
            .map { ids -> ids.filter { it > 0 }.toSet() }
            .distinctUntilChanged()
}
