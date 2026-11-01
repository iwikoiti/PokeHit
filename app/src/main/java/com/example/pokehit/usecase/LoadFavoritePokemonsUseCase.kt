package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.DetailedPokemon
import com.example.pokehit.repository.PokemonRepository

interface ILoadFavoritePokemonsUseCase {
    suspend operator fun invoke(): ApiResult<List<DetailedPokemon>>
}

class LoadFavoritePokemonsUseCase(
    private val repository: PokemonRepository
) : ILoadFavoritePokemonsUseCase {

    override suspend fun invoke(): ApiResult<List<DetailedPokemon>> =
        repository.loadFavoritePokemons()
}