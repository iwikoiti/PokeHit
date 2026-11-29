package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.repository.PokemonRepository

interface ILoadPokemonPageUseCase {
    suspend operator fun invoke(
        limit: Int,
        offset: Int,
        query: String = "",
        types: Set<String> = emptySet()
    ): ApiResult<List<BasicPokemon>>
}

class LoadPokemonPageUseCase(
    private val repository: PokemonRepository
) : ILoadPokemonPageUseCase {
    override suspend operator fun invoke(
        limit: Int,
        offset: Int,
        query: String,
        types: Set<String>
    ): ApiResult<List<BasicPokemon>> =
        repository.loadPokemonListWithTypes(limit, offset, query, types)
}