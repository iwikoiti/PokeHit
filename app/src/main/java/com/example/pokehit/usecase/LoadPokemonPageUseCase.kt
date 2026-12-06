package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.repository.PokemonRepository
import javax.inject.Inject

interface ILoadPokemonPageUseCase {
    suspend operator fun invoke(
        limit: Int,
        offset: Int,
        query: String = "",
        types: Set<String> = emptySet()
    ): ApiResult<List<BasicPokemon>>
}

class LoadPokemonPageUseCase @Inject constructor(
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