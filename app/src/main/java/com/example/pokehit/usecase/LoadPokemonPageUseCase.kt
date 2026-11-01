package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.repository.PokemonRepository

interface ILoadPokemonPageUseCase {
    suspend operator fun invoke(limit: Int, offset: Int): ApiResult<List<BasicPokemon>>
}

class LoadPokemonPageUseCase(
    private val repository: PokemonRepository
) : ILoadPokemonPageUseCase {
    override suspend fun invoke(limit: Int, offset: Int): ApiResult<List<BasicPokemon>> =
        repository.loadPokemonListWithTypes(limit, offset)
}