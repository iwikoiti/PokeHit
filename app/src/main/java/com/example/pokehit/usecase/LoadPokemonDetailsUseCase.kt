package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.DetailedPokemon
import com.example.pokehit.repository.PokemonRepository
import javax.inject.Inject

interface ILoadPokemonDetailsUseCase {
    suspend operator fun invoke(pokemonId: Int): ApiResult<DetailedPokemon>
}

class LoadPokemonDetailsUseCase @Inject constructor(
    private val repository: PokemonRepository
) : ILoadPokemonDetailsUseCase {

    override suspend fun invoke(pokemonId: Int): ApiResult<DetailedPokemon> =
        if (pokemonId <= 0) {
            ApiResult.Error(IllegalArgumentException("Invalid pokemon id: $pokemonId"))
        } else {
            repository.loadPokemonDetails(pokemonId)
        }
}
