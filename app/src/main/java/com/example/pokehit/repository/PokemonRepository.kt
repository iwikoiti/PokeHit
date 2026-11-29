package com.example.pokehit.repository

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.model.DetailedPokemon
import kotlinx.coroutines.flow.Flow

interface PokemonRepository {

    // Список
    suspend fun loadPokemonListWithTypes(
        limit: Int,
        offset: Int,
        query: String = "",
        types: Set<String> = emptySet()
    ): ApiResult<List<BasicPokemon>>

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