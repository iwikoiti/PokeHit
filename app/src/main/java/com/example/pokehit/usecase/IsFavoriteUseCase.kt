package com.example.pokehit.usecase

import com.example.pokehit.repository.PokemonRepository

interface IIsFavoriteUseCase {
    suspend operator fun invoke(pokemonId: Int): Boolean
}

class IsFavoriteUseCase(
    private val repository: PokemonRepository
) : IIsFavoriteUseCase {
    override suspend fun invoke(pokemonId: Int): Boolean = repository.isFavorite(pokemonId)
}