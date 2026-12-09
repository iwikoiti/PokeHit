package com.example.pokehit.repository

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.model.DetailedPokemon
import com.example.pokehit.model.PokemonPage
import com.example.pokehit.model.StatFilters
import kotlinx.coroutines.flow.Flow

interface PokemonRepository {

    // Список
    suspend fun loadPokemonListWithTypes(
        limit: Int,
        offset: Int,
        query: String = "",
        types: Set<String> = emptySet()
    ): ApiResult<List<BasicPokemon>>

    // Список с дополнительным фильтром по росту, весу и базовым характеристикам.
    // Возвращает страницу вместе с признаком «есть ли ещё результаты».
    suspend fun loadPokemonListWithFilters(
        limit: Int,
        offset: Int,
        query: String,
        types: Set<String>,
        filters: StatFilters
    ): ApiResult<PokemonPage>

    // Детали
    suspend fun loadPokemonDetails(pokemonId: Int): ApiResult<DetailedPokemon>

    // Избранное
    suspend fun addToFavorites(pokemonId: Int): ApiResult<Unit>
    suspend fun removeFromFavorites(pokemonId: Int): ApiResult<Unit>
    suspend fun isFavorite(pokemonId: Int): Boolean
    fun getFavoritesFlow(): Flow<Set<Int>>
    suspend fun loadFavoritePokemons(): ApiResult<List<DetailedPokemon>>

    // Кэш
    suspend fun clearCache()
}