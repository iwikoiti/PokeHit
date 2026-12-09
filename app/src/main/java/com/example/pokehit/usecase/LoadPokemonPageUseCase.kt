package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.PokemonPage
import com.example.pokehit.model.StatFilters
import com.example.pokehit.repository.PokemonRepository
import javax.inject.Inject

interface ILoadPokemonPageUseCase {
    suspend operator fun invoke(
        limit: Int,
        offset: Int,
        query: String = "",
        types: Set<String> = emptySet()
    ): ApiResult<PokemonPage>

    // Тот же сценарий, но с фильтром по росту, весу и базовым характеристикам.
    suspend operator fun invoke(
        limit: Int,
        offset: Int,
        query: String,
        types: Set<String>,
        filters: StatFilters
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

        return when (
            val result = repository.loadPokemonListWithTypes(
                limit = safeLimit,
                offset = safeOffset,
                query = query.normalizedQuery(),
                types = types.normalizedTypes()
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

    override suspend fun invoke(
        limit: Int,
        offset: Int,
        query: String,
        types: Set<String>,
        filters: StatFilters
    ): ApiResult<PokemonPage> {
        val safeLimit = limit.coerceIn(1, MAX_PAGE_SIZE)
        val safeOffset = offset.coerceAtLeast(0)

        return when (
            val result = repository.loadPokemonListWithFilters(
                limit = safeLimit,
                offset = safeOffset,
                query = query.normalizedQuery(),
                types = types.normalizedTypes(),
                // Диапазоны с перепутанными границами отбрасываем.
                filters = filters.filterValues { it.first <= it.last }
            )
        ) {
            is ApiResult.Success -> ApiResult.Success(
                result.data.copy(items = result.data.items.distinctBy { it.id })
            )

            is ApiResult.Error -> result
        }
    }

    private fun String.normalizedQuery(): String = trim().take(MAX_QUERY_LENGTH)

    private fun Set<String>.normalizedTypes(): Set<String> = this
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .toSet()

    private companion object {
        const val MAX_PAGE_SIZE = 100
        const val MAX_QUERY_LENGTH = 64
    }
}
