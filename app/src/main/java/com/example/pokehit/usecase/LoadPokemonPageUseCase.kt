package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.PokemonPage
import com.example.pokehit.repository.PokemonRepository
import javax.inject.Inject

interface ILoadPokemonPageUseCase {
    suspend operator fun invoke(
        limit: Int,
        offset: Int,
        query: String = "",
        types: Set<String> = emptySet()
    ): ApiResult<PokemonPage>
}

class LoadPokemonPageUseCase @Inject constructor(
    private val repository: PokemonRepository
) : ILoadPokemonPageUseCase {

    override suspend fun invoke(
        limit: Int,
        offset: Int,
        query: String,
        types: Set<String>
    ): ApiResult<PokemonPage> {
        val safeLimit = limit.coerceIn(1, MAX_PAGE_SIZE)
        val safeOffset = offset.coerceAtLeast(0)
        val normalizedQuery = query.trim().take(MAX_QUERY_LENGTH)
        val normalizedTypes = types
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        return when (
            val result = repository.loadPokemonListWithTypes(
                limit = safeLimit,
                offset = safeOffset,
                query = normalizedQuery,
                types = normalizedTypes
            )
        ) {
            is ApiResult.Success -> ApiResult.Success(
                PokemonPage(
                    items = result.data.distinctBy { it.id },
                    hasMore = result.data.size == safeLimit
                )
            )

            is ApiResult.Error -> result
        }
    }

    private companion object {
        const val MAX_PAGE_SIZE = 100
        const val MAX_QUERY_LENGTH = 64
    }
}
