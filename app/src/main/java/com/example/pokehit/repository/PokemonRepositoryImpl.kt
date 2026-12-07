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
import com.example.pokehit.api.PokemonListItem
import kotlinx.coroutines.CancellationException
import com.example.pokehit.api.PokemonSprites
import javax.inject.Inject

class PokemonRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val database: AppDatabase
) : PokemonRepository {

    /**
     * LRU-кэш деталей: не больше [MAX_CACHE_SIZE] записей.
     * accessOrder = true — при чтении запись становится «свежей»,
     * поэтому при переполнении вытесняется самая давно использованная.
     */
    private val cache = object : LinkedHashMap<Int, DetailedPokemon>(
        MAX_CACHE_SIZE, 0.75f, true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<Int, DetailedPokemon>?
        ): Boolean = size > MAX_CACHE_SIZE
    }
    private val cacheMutex = Mutex()

    private val namesMutex = Mutex()
    private var nameIndex: List<PokemonListItem>? = null

    private val typesMutex = Mutex()
    private val typeMembersCache = mutableMapOf<String, Set<String>>()

    override suspend fun loadPokemonDetails(pokemonId: Int): ApiResult<DetailedPokemon> {
        cacheMutex.withLock { cache[pokemonId]?.let { return ApiResult.Success(it) } }
        return try {
            // у альтернативных форм ID покемона и ID вида могут отличаться
            val pokemonResponse = apiService.getPokemon(pokemonId)
            val speciesId = pokemonResponse.species?.url?.let(::idFromUrl) ?: pokemonId

            val speciesResponse = try {
                apiService.getPokemonSpecies(speciesId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("PokeRepo", "species failed for $speciesId", e)
                null
            }
            val detailed = convertToDetailed(pokemonResponse, speciesResponse)
            cacheMutex.withLock { cache[pokemonId] = detailed }
            ApiResult.Success(detailed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Error(e)
        }
    }

    private suspend fun getNameIndex(): List<PokemonListItem> = namesMutex.withLock {
        nameIndex?.let { return it }

        val all = mutableListOf<PokemonListItem>()
        var offset = 0
        val pageSize = 200

        while (true) {
            val page = apiService.getPokemonList(pageSize, offset)
            all += page.results.filter { it.id > 0 }
            offset += pageSize

            if (page.results.isEmpty() || page.results.size < pageSize || all.size >= page.count) {
                break
            }
        }

        nameIndex = all
        all
    }

    private suspend fun getTypeMembers(type: String): Set<String> {
        val normalizedType = type.lowercase()

        typesMutex.withLock {
            typeMembersCache[normalizedType]?.let { return it }
        }

        val members = apiService.getPokemonByType(normalizedType)
            .pokemon
            .map { it.pokemon.name.lowercase() }
            .toSet()

        typesMutex.withLock {
            typeMembersCache[normalizedType] = members
        }
        return members
    }

    private fun PokemonListItem.matchesQuery(query: String): Boolean {
        if (query.isBlank()) return true
        val normalizedName = name.lowercase().replace('-', ' ')
        val normalizedQuery = query.trim().lowercase().replace('-', ' ')
        return normalizedName.contains(normalizedQuery)
    }

    private suspend fun loadBasicPokemon(item: PokemonListItem): BasicPokemon {
        return try {
            val response = apiService.getPokemon(item.id)
            BasicPokemon(
                id = response.id,
                name = response.name,
                imageUrl = response.sprites.primaryImageUrl(response.id),
                types = response.types.map { it.type.name }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PokeRepo", "basic pokemon failed for ${item.id}", e)
            BasicPokemon(
                id = item.id,
                name = item.name,
                imageUrl = fallbackArtworkUrl(item.id),
                types = emptyList()
            )
        }
    }

    private fun fallbackArtworkUrl(id: Int): String =
        "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/$id.png"

    private fun idFromUrl(url: String): Int? =
        url.trimEnd('/').substringAfterLast('/').toIntOrNull()

    private fun PokemonSprites.primaryImageUrl(fallbackId: Int): String =
        other?.officialArtwork?.frontDefault
            ?: other?.home?.frontDefault
            ?: frontDefault
            ?: fallbackArtworkUrl(fallbackId)

    /**
     * Галерея — те же 4 изображения, что и в TestAiPokeHit:
     * HOME (обычный и shiny), пиксельный shiny-спрайт и официальный арт shiny.
     * Основной обычный арт показывается отдельно крупной картинкой сверху,
     * поэтому в галерею он не дублируется.
     */
    private fun PokemonSprites.galleryImages(fallbackId: Int): List<String> {
        val urls = listOfNotNull(
            other?.home?.frontDefault,
            other?.home?.frontShiny,
            frontShiny,
            other?.officialArtwork?.frontShiny
        ).filter { it.isNotBlank() }.distinct()

        return urls.ifEmpty { listOf(primaryImageUrl(fallbackId)) }
    }

    override suspend fun clearCache() {
        cacheMutex.withLock {
            cache.clear()
        }
        namesMutex.withLock {
            nameIndex = null
        }
        typesMutex.withLock {
            typeMembersCache.clear()
        }
        Log.d("PokeRepo", "Cache cleared")
    }

    private fun convertToDetailed(
        response: PokemonResponse,
        speciesResponse: PokemonSpeciesResponse?
    ): DetailedPokemon {
        val imageUrl = response.sprites.primaryImageUrl(response.id)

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
            ?: speciesResponse?.flavorTextEntries
                ?.firstOrNull()
                ?.getDescriptionFallback()

        return DetailedPokemon(
            basicInfo = basicInfo,
            height = response.height,
            weight = response.weight,
            baseExperience = response.baseExperience,
            stats = stats,
            abilities = response.abilities.map { it.ability.name },
            description = description,
            homeImageUrl = response.sprites.other?.home?.frontDefault,
            galleryImages = response.sprites.galleryImages(response.id)
        )
    }


    override suspend fun addToFavorites(pokemonId: Int): ApiResult<Unit> = try {
        database.favoritePokemonDao().addToFavorites(FavoritePokemonEntity(pokemonId))
        ApiResult.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("PokeRepo", "addToFavorites failed for $pokemonId", e)
        ApiResult.Error(e)
    }

    override suspend fun removeFromFavorites(pokemonId: Int): ApiResult<Unit> = try {
        database.favoritePokemonDao().removeFromFavorites(pokemonId)
        ApiResult.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("PokeRepo", "removeFromFavorites failed for $pokemonId", e)
        ApiResult.Error(e)
    }

    override suspend fun isFavorite(pokemonId: Int): Boolean = try {
        database.favoritePokemonDao().isFavorite(pokemonId) > 0
    } catch (e: CancellationException) {
        throw e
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
        } catch (e: CancellationException) {
            throw e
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

    override suspend fun loadPokemonListWithTypes(
        limit: Int,
        offset: Int,
        query: String,
        types: Set<String>
    ): ApiResult<List<BasicPokemon>> {
        return try {
            Log.d("PokeRepo", "loadPokemonListWithTypes: limit=$limit, offset=$offset, query=$query, types=$types")

            val index = getNameIndex()

            val typeFilter: Set<String>? = if (types.isEmpty()) {
                null
            } else {
                types.map { getTypeMembers(it) }
                    .reduce { acc, names -> acc intersect names }
            }

            val filtered = index.filter { item ->
                (typeFilter == null || item.name.lowercase() in typeFilter) &&
                        item.matchesQuery(query)
            }

            val slice = filtered.drop(offset).take(limit)
            if (slice.isEmpty()) {
                return ApiResult.Success(emptyList())
            }

            val semaphore = Semaphore(permits = 8)
            val items = coroutineScope {
                slice.map { item ->
                    async {
                        semaphore.withPermit { loadBasicPokemon(item) }
                    }
                }.awaitAll()
            }

            ApiResult.Success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("PokeRepo", "loadPokemonListWithTypes failed", e)
            ApiResult.Error(e)
        }
    }

    private companion object {
        /** Максимальное число деталей покемонов в in-memory кэше. */
        const val MAX_CACHE_SIZE = 100
    }
}
