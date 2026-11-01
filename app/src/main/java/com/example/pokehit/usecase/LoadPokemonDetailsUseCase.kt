package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.DetailedPokemon
import com.example.pokehit.repository.PokemonRepository

interface ILoadPokemonDetailsUseCase {
    suspend operator fun invoke(pokemonId: Int): ApiResult<DetailedPokemon>
}

class LoadPokemonDetailsUseCase(
    private val repository: PokemonRepository
) : ILoadPokemonDetailsUseCase {
    override suspend fun invoke(pokemonId: Int): ApiResult<DetailedPokemon> =
        repository.loadPokemonDetails(pokemonId)
}