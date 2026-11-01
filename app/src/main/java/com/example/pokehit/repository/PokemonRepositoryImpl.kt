package com.example.pokehit.repository

import android.util.Log
import com.example.pokehit.api.ApiResult
import com.example.pokehit.api.ApiService
import com.example.pokehit.api.PokemonResponse
import com.example.pokehit.api.PokemonSpeciesResponse
import com.example.pokehit.database.AppDatabase
import com.example.pokehit.database.FavoritePokemonEntity
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.model.DetailedPokemon
import com.example.pokehit.model.PokemonStat
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.IOException

class PokemonRepositoryImpl(
    private val apiService: ApiService,
    private val database: AppDatabase
): PokemonRepository {
    private val cache = mutableMapOf<Int, DetailedPokemon>()
    private val cacheMutex = Mutex()
    override suspend fun loadPokemonDetails(pokemonId: Int): ApiResult<DetailedPokemon> {
        cacheMutex.withLock { cache[pokemonId]?.let { return ApiResult.Success(it) } }
        return try {
            val pokemonResponse = apiService.getPokemon(pokemonId)
            val speciesResponse = runCatching { apiService.getPokemonSpecies(pokemonId) }.getOrNull()
            val detailed = convertToDetailed(pokemonResponse, speciesResponse)
            cacheMutex.withLock { cache[pokemonId] = detailed }
            ApiResult.Success(detailed)
        } catch (e: Exception) {
            ApiResult.Error(e)
        }
    }

    override suspend fun clearCache() {
        cacheMutex.withLock {
            cache.clear()
            Log.d("PokeRepo", "Cache cleared")
        }
    }

    private fun convertToDetailed(
        response: PokemonResponse,
        speciesResponse: PokemonSpeciesResponse?
    ): DetailedPokemon {
        val imageUrl = response.sprites.other?.officialArtwork?.frontDefault
            ?: response.sprites.frontDefault
            ?: ""

        val basicInfo = BasicPokemon(
            id = response.id,
            name = response.name,
            imageUrl = imageUrl,
            types = response.types.map { it.type.name }
        )

        val stats = response.stats.map { stat ->
            PokemonStat(
                name = stat.stat.name,
                baseStat = stat.baseStat,
                effort = stat.effort
            )
        }

        val description = speciesResponse?.flavorTextEntries
            ?.firstOrNull { it.language.name == "en" }
            ?.getDescription()

        return DetailedPokemon(
            basicInfo = basicInfo,
            height = response.height,
            weight = response.weight,
            baseExperience = response.baseExperience,
            stats = stats,
            abilities = response.abilities.map { it.ability.name },
            description = description,
            homeImageUrl = response.sprites.other?.home?.frontDefault ?: response.sprites.other?.officialArtwork?.frontDefault ?: imageUrl
        )
    }

    override suspend fun addToFavorites(pokemonId: Int): ApiResult<Unit> = try {
        database.favoritePokemonDao().addToFavorites(FavoritePokemonEntity(pokemonId))
        ApiResult.Success(Unit)
    } catch (e: Exception) {
        Log.e("PokeRepo", "addToFavorites failed for $pokemonId", e)
        ApiResult.Error(e)
    }

    override suspend fun removeFromFavorites(pokemonId: Int): ApiResult<Unit> = try {
        database.favoritePokemonDao().removeFromFavorites(pokemonId)
        ApiResult.Success(Unit)
    } catch (e: Exception) {
        Log.e("PokeRepo", "removeFromFavorites failed for $pokemonId", e)
        ApiResult.Error(e)
    }

    override suspend fun isFavorite(pokemonId: Int): Boolean = try {
        database.favoritePokemonDao().isFavorite(pokemonId) > 0
    } catch (e: Exception) {
        Log.e("PokeRepo", "isFavorite failed for $pokemonId", e)
        false
    }

    override fun getFavoritesFlow(): Flow<Set<Int>> {
        return database.favoritePokemonDao().getFavoritesFlow()
            .map { entities -> entities.map { it.pokemonId }.toSet() }
    }

    override suspend fun loadFavoritePokemons(): ApiResult<List<DetailedPokemon>> {
        val favoriteIds: List<Int> = try {
            database.favoritePokemonDao()
                .getAllFavorites()
                .map { it.pokemonId }
        } catch (e: Exception) {
            Log.e("PokeRepo", "loadFavoritePokemons: DB read failed", e)
            return ApiResult.Error(e)
        }
        if (favoriteIds.isEmpty()) {
            return ApiResult.Success(emptyList())
        }
        val results: List<Pair<Int, ApiResult<DetailedPokemon>>> = coroutineScope {
            favoriteIds.map { id ->
                async { id to loadPokemonDetails(id) }
            }.awaitAll()
        }
        val loaded = results.mapNotNull { (id, result) ->
            when (result) {
                is ApiResult.Success -> result.data
                is ApiResult.Error -> {
                    Log.w("PokeRepo", "favorite details failed for $id", result.exception)
                    null
                }
            }
        }
        return if (loaded.isEmpty()) {
            val cause = results.firstNotNullOfOrNull { (_, r) ->
                (r as? ApiResult.Error)?.exception
            } ?: IOException("All favorite details failed to load")
            Log.e("PokeRepo", "loadFavoritePokemons: all ${favoriteIds.size} details failed", cause)
            ApiResult.Error(cause)
        } else {
            ApiResult.Success(loaded)
        }
    }

    private suspend fun loadPokemonTypes(id: Int): List<String> {
        val response = apiService.getPokemon(id)
        return response.types.map { it.type.name }
    }

    override  suspend fun loadPokemonListWithTypes(limit: Int, offset: Int): ApiResult<List<BasicPokemon>> {
        return try {
            Log.d("PokeRepo", "Loading pokemon list with types: limit=$limit, offset=$offset")
            val response = apiService.getPokemonList(limit, offset)
            val basicList = response.results.map { item ->
                BasicPokemon(
                    id = item.id,
                    name = item.name,
                    imageUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/${item.id}.png",
                    types = emptyList()
                )
            }
            val semaphore = Semaphore(permits = 8)
            val withTypes = coroutineScope {
                basicList.map { basic ->
                    async {
                        semaphore.withPermit {
                            runCatching { loadPokemonTypes(basic.id) }
                                .fold(
                                    onSuccess = { types -> basic.copy(types = types) },
                                    onFailure = { e ->
                                        Log.w("PokeRepo", "types failed for ${basic.id}", e)
                                        basic
                                    }
                                )
                        }
                    }
                }.awaitAll()
            }
            ApiResult.Success(withTypes)
        } catch (e: Exception) {
            Log.e("PokeRepo", "loadPokemonListWithTypes failed (limit=$limit, offset=$offset)", e)
            ApiResult.Error(e)
        }
    }
}
