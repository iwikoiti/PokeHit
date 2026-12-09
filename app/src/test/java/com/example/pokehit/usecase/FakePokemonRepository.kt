package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.model.DetailedPokemon
import com.example.pokehit.model.PokemonPage
import com.example.pokehit.model.StatFilters
import com.example.pokehit.repository.PokemonRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Заменяет сеть PokeAPI и Room в тестах доменного слоя.
 *
 * Никаких реальных запросов не выполняется: ответы задаются через
 * [pageResult], [favoritesResult] и [detailsResult]. Состояние сбрасывается
 * в `@After` через [reset], поэтому тесты не зависят от порядка запуска.
 */
class FakePokemonRepository : PokemonRepository {

    var pageResult: ApiResult<PokemonPage> =
        ApiResult.Success(PokemonPage(items = emptyList(), hasMore = false))
    var favoritesResult: ApiResult<List<DetailedPokemon>> = ApiResult.Success(emptyList())
    var detailsResult: ApiResult<DetailedPokemon> =
        ApiResult.Error(IllegalStateException("details are not stubbed"))

    /** Имитация таблицы `favorite_pokemon` из Room. */
    val favoriteIds: MutableSet<Int> = mutableSetOf()

    var loadPageCalls = 0
    var loadFavoritesCalls = 0
    var isFavoriteCalls = 0
    var addCalls = 0
    var removeCalls = 0
    var clearCacheCalls = 0

    var lastLimit = Int.MIN_VALUE
    var lastOffset = Int.MIN_VALUE
    var lastQuery = ""
    var lastTypes: Set<String> = emptySet()
    var lastFilters: StatFilters = emptyMap()

    override suspend fun loadPokemonListWithTypes(
        limit: Int,
        offset: Int,
        query: String,
        types: Set<String>
    ): ApiResult<List<BasicPokemon>> =
        when (val result = loadPokemonListWithFilters(limit, offset, query, types, emptyMap())) {
            is ApiResult.Success -> ApiResult.Success(result.data.items)
            is ApiResult.Error -> result
        }

    override suspend fun loadPokemonListWithFilters(
        limit: Int,
        offset: Int,
        query: String,
        types: Set<String>,
        filters: StatFilters
    ): ApiResult<PokemonPage> {
        loadPageCalls++
        lastLimit = limit
        lastOffset = offset
        lastQuery = query
        lastTypes = types
        lastFilters = filters
        return pageResult
    }

    override suspend fun loadPokemonDetails(pokemonId: Int): ApiResult<DetailedPokemon> =
        detailsResult

    override suspend fun addToFavorites(pokemonId: Int): ApiResult<Unit> {
        addCalls++
        favoriteIds += pokemonId
        return ApiResult.Success(Unit)
    }

    override suspend fun removeFromFavorites(pokemonId: Int): ApiResult<Unit> {
        removeCalls++
        favoriteIds -= pokemonId
        return ApiResult.Success(Unit)
    }

    override suspend fun isFavorite(pokemonId: Int): Boolean {
        isFavoriteCalls++
        return pokemonId in favoriteIds
    }

    override fun getFavoritesFlow(): Flow<Set<Int>> = flowOf(favoriteIds.toSet())

    override suspend fun loadFavoritePokemons(): ApiResult<List<DetailedPokemon>> {
        loadFavoritesCalls++
        return favoritesResult
    }

    override suspend fun clearCache() {
        clearCacheCalls++
    }

    /** Полный сброс состояния между тестами. */
    fun reset() {
        pageResult = ApiResult.Success(PokemonPage(items = emptyList(), hasMore = false))
        favoritesResult = ApiResult.Success(emptyList())
        detailsResult = ApiResult.Error(IllegalStateException("details are not stubbed"))
        favoriteIds.clear()

        loadPageCalls = 0
        loadFavoritesCalls = 0
        isFavoriteCalls = 0
        addCalls = 0
        removeCalls = 0
        clearCacheCalls = 0

        lastLimit = Int.MIN_VALUE
        lastOffset = Int.MIN_VALUE
        lastQuery = ""
        lastTypes = emptySet()
        lastFilters = emptyMap()
    }
}
