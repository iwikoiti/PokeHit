package com.example.pokehit.usecase

import com.example.pokehit.repository.PokemonRepository
import javax.inject.Inject

interface IIsFavoriteUseCase {
    suspend operator fun invoke(pokemonId: Int): Boolean
}

class IsFavoriteUseCase @Inject constructor(
    private val repository: PokemonRepository
) : IIsFavoriteUseCase {
    override suspend fun invoke(pokemonId: Int): Boolean = repository.isFavorite(pokemonId)
}