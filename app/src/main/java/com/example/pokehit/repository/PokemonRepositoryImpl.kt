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
import com.example.pokehit.model.PokemonMetrics
import com.example.pokehit.model.PokemonPage
import com.example.pokehit.model.PokemonStat
import com.example.pokehit.model.StatFilters
import com.example.pokehit.model.matchesAll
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

    // Характеристики уже загруженных покемонов. Нужны, чтобы при листании
    // отфильтрованного списка не скачивать одни и те же ответы повторно.
    private val metricsMutex = Mutex()
    private val metricsCache = mutableMapOf<Int, BasicPokemon>()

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
                types = response.types.map { it.type.name },
                metrics = response.toMetrics()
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

    private fun PokemonResponse.toMetrics(): PokemonMetrics = PokemonMetrics(
        height = height,
        weight = weight,
        baseExperience = baseExperience,
        stats = stats.associate { it.stat.name.lowercase() to it.baseStat }
    )

    private fun idFromUrl(url: String): Int? =
        url.trimEnd('/').substringAfterLast('/').toIntOrNull()

    private fun PokemonSprites.primaryImageUrl(fallbackId: Int): String =
        other?.officialArtwork?.frontDefault
            ?: other?.home?.frontDefault
            ?: frontDefault
            ?: fallbackArtworkUrl(fallbackId)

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
        metricsMutex.withLock {
            metricsCache.clear()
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
            types = response.types.map { it.type.name },
            metrics = response.toMetrics()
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
            val filtered = findCandidates(index, query, types)

            val slice = filtered.drop(offset).take(limit)
            if (slice.isEmpty()) {
                return ApiResult.Success(emptyList())
            }

            ApiResult.Success(loadBasicPokemons(slice))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("PokeRepo", "loadPokemonListWithTypes failed", e)
            ApiResult.Error(e)
        }
    }

    override suspend fun loadPokemonListWithFilters(
        limit: Int,
        offset: Int,
        query: String,
        types: Set<String>,
        filters: StatFilters
    ): ApiResult<PokemonPage> {
        return try {
            val index = getNameIndex()
            val candidates = findCandidates(index, query, types)

            if (filters.isEmpty()) {
                val slice = candidates.drop(offset).take(limit)
                val items = if (slice.isEmpty()) {
                    emptyList()
                } else {
                    loadBasicPokemons(slice)
                }
                return ApiResult.Success(
                    PokemonPage(
                        items = items,
                        hasMore = offset + items.size < candidates.size
                    )
                )
            }

            ApiResult.Success(loadStatFilteredPage(candidates, filters, limit, offset))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("PokeRepo", "loadPokemonListWithFilters failed", e)
            ApiResult.Error(e)
        }
    }

    /**
     * Имена, подходящие под поиск и фильтр по типам.
     * Типы пересекаются: покемон должен иметь все выбранные типы.
     */
    private suspend fun findCandidates(
        index: List<PokemonListItem>,
        query: String,
        types: Set<String>
    ): List<PokemonListItem> {
        val typeFilter: Set<String>? = if (types.isEmpty()) {
            null
        } else {
            types.map { getTypeMembers(it) }
                .reduce { acc, names -> acc intersect names }
        }

        return index.filter { item ->
            (typeFilter == null || item.name.lowercase() in typeFilter) &&
                    item.matchesQuery(query)
        }
    }

    /**
     * Страница с фильтром по характеристикам.
     *
     * PokeAPI не умеет искать по диапазону статов, поэтому характеристики
     * загружаются по ходу перебора кандидатов и кешируются. Перебор идёт
     * с начала списка и останавливается, когда набрана нужная страница.
     */
    private suspend fun loadStatFilteredPage(
        candidates: List<PokemonListItem>,
        filters: StatFilters,
        limit: Int,
        offset: Int
    ): PokemonPage {
        val items = mutableListOf<BasicPokemon>()
        var skipped = 0
        var cursor = 0

        while (cursor < candidates.size) {
            val chunk = candidates.subList(
                cursor,
                minOf(cursor + STAT_BATCH_SIZE, candidates.size)
            )
            cursor += chunk.size

            for (pokemon in loadBasicPokemonsFromCache(chunk)) {
                val metrics = pokemon.metrics ?: continue
                if (!metrics.matchesAll(filters)) continue

                if (skipped < offset) {
                    skipped++
                    continue
                }

                if (items.size >= limit) {
                    return PokemonPage(items, hasMore = true)
                }
                items += pokemon
            }
        }

        return PokemonPage(items, hasMore = false)
    }

    /** Загружает характеристики, по возможности беря их из кеша. */
    private suspend fun loadBasicPokemonsFromCache(
        items: List<PokemonListItem>
    ): List<BasicPokemon> {
        val cached = metricsMutex.withLock {
            items.associate { it.id to metricsCache[it.id] }
        }
        val missing = items.filter { cached[it.id] == null }

        val loaded = if (missing.isEmpty()) {
            emptyList()
        } else {
            loadBasicPokemons(missing).also { result ->
                metricsMutex.withLock {
                    result.forEach { pokemon ->
                        if (pokemon.metrics != null) {
                            metricsCache[pokemon.id] = pokemon
                        }
                    }
                }
            }
        }
        val loadedById = loaded.associateBy { it.id }

        return items.mapNotNull { cached[it.id] ?: loadedById[it.id] }
    }

    private suspend fun loadBasicPokemons(
        items: List<PokemonListItem>
    ): List<BasicPokemon> {
        val semaphore = Semaphore(permits = 8)
        return coroutineScope {
            items.map { item ->
                async {
                    semaphore.withPermit { loadBasicPokemon(item) }
                }
            }.awaitAll()
        }
    }

    private companion object {
        const val MAX_CACHE_SIZE = 100
        const val STAT_BATCH_SIZE = 20
    }
}
