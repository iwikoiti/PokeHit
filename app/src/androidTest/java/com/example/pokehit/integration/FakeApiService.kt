package com.example.pokehit.integration

import com.example.pokehit.api.ApiService
import com.example.pokehit.api.FlavorTextEntry
import com.example.pokehit.api.NamedApiResource
import com.example.pokehit.api.PokemonAbility
import com.example.pokehit.api.PokemonListResponse
import com.example.pokehit.api.PokemonListItem
import com.example.pokehit.api.PokemonResponse
import com.example.pokehit.api.PokemonSpeciesResponse
import com.example.pokehit.api.PokemonSprites
import com.example.pokehit.api.PokemonStat
import com.example.pokehit.api.PokemonType
import com.example.pokehit.api.PokemonTypeEntry
import com.example.pokehit.api.PokemonTypeResponse
import com.example.pokehit.api.PokemonTypeSlot

/**
 * Описание покемона для [FakeApiService].
 * [stats] — базовые характеристики по именам PokeAPI (`hp`, `attack`, ...).
 */
data class FakePokemon(
    val id: Int,
    val name: String,
    val types: List<String>,
    val height: Int,
    val weight: Int,
    val baseExperience: Int?,
    val stats: Map<String, Int>,
    val abilities: List<String> = emptyList(),
    val description: String? = null
)

/**
 * In-memory реализация [ApiService]. Ни одного реального запроса в PokeAPI:
 * все данные приходят из локального каталога. Состояние сбрасывается [reset].
 */
class FakeApiService(
    private val catalog: List<FakePokemon> = defaultCatalog(),
    private val typeMembers: Map<String, Set<String>> = defaultTypeMembers()
) : ApiService {

    private val idToPokemon = catalog.associateBy { it.id }
    private val nameToPokemon = catalog.associateBy { it.name.lowercase() }

    var listCalls = 0
        private set
    var pokemonCalls = 0
        private set

    override suspend fun getPokemonList(limit: Int, offset: Int): PokemonListResponse {
        listCalls++
        val slice = catalog.drop(offset).take(limit).map { pokemon ->
            PokemonListItem(name = pokemon.name, url = pokemonUrl(pokemon.id))
        }
        return PokemonListResponse(
            count = catalog.size,
            next = if (offset + limit < catalog.size) "https://fake.local/next" else null,
            previous = if (offset > 0) "https://fake.local/previous" else null,
            results = slice
        )
    }

    override suspend fun getPokemon(id: Int): PokemonResponse {
        pokemonCalls++
        val pokemon = idToPokemon[id]
            ?: throw NoSuchElementException("Pokemon $id is not in the fake catalog")
        return pokemon.toResponse()
    }

    override suspend fun getPokemonSpecies(id: Int): PokemonSpeciesResponse {
        val pokemon = idToPokemon[id]
            ?: throw NoSuchElementException("Pokemon species $id is not in the fake catalog")
        return PokemonSpeciesResponse(
            id = id,
            name = pokemon.name,
            flavorTextEntries = listOf(
                FlavorTextEntry(
                    flavorText = pokemon.description ?: "No description available.",
                    language = NamedApiResource(
                        name = "en",
                        url = "https://fake.local/language/en/"
                    )
                )
            )
        )
    }

    override suspend fun getPokemonByType(name: String): PokemonTypeResponse {
        val members = typeMembers[name.lowercase()].orEmpty()
        return PokemonTypeResponse(
            pokemon = members.map { member ->
                val pokemon = nameToPokemon.getValue(member.lowercase())
                PokemonTypeSlot(
                    pokemon = PokemonTypeEntry(
                        name = pokemon.name,
                        url = pokemonUrl(pokemon.id)
                    )
                )
            }
        )
    }

    /** Сброс счётчиков между тестами, чтобы тесты не зависели от порядка запуска. */
    fun reset() {
        listCalls = 0
        pokemonCalls = 0
    }

    private fun FakePokemon.toResponse(): PokemonResponse = PokemonResponse(
        id = id,
        name = name,
        height = height,
        weight = weight,
        baseExperience = baseExperience,
        types = types.mapIndexed { index, type ->
            PokemonType(
                slot = index + 1,
                type = NamedApiResource(type, "https://fake.local/type/$type/")
            )
        },
        stats = stats.map { (statName, value) ->
            PokemonStat(
                baseStat = value,
                effort = 0,
                stat = NamedApiResource(statName, "https://fake.local/stat/$statName/")
            )
        },
        abilities = abilities.mapIndexed { index, ability ->
            PokemonAbility(
                isHidden = false,
                slot = index + 1,
                ability = NamedApiResource(ability, "https://fake.local/ability/$ability/")
            )
        },
        sprites = PokemonSprites(
            frontDefault = artworkUrl(id),
            backDefault = null,
            frontShiny = null,
            backShiny = null,
            other = null
        ),
        species = null
    )

    private fun pokemonUrl(id: Int): String = "https://fake.local/pokemon/$id/"

    private fun artworkUrl(id: Int): String = "https://fake.local/artwork/$id.png"

    companion object {

        fun defaultCatalog(): List<FakePokemon> = listOf(
            FakePokemon(
                id = 4,
                name = "charmander",
                types = listOf("fire"),
                height = 6,
                weight = 85,
                baseExperience = 62,
                stats = mapOf(
                    "hp" to 39,
                    "attack" to 52,
                    "defense" to 43,
                    "special-attack" to 60,
                    "special-defense" to 50,
                    "speed" to 65
                ),
                abilities = listOf("blaze"),
                description = "A flame burns on the tip of its tail."
            ),
            FakePokemon(
                id = 5,
                name = "charmeleon",
                types = listOf("fire"),
                height = 11,
                weight = 190,
                baseExperience = 142,
                stats = mapOf(
                    "hp" to 58,
                    "attack" to 64,
                    "defense" to 58,
                    "special-attack" to 80,
                    "special-defense" to 65,
                    "speed" to 80
                ),
                abilities = listOf("blaze"),
                description = "It has a barbaric nature."
            ),
            FakePokemon(
                id = 7,
                name = "squirtle",
                types = listOf("water"),
                height = 5,
                weight = 90,
                baseExperience = 63,
                stats = mapOf(
                    "hp" to 44,
                    "attack" to 48,
                    "defense" to 65,
                    "special-attack" to 50,
                    "special-defense" to 64,
                    "speed" to 43
                ),
                abilities = listOf("torrent"),
                description = "It shelters itself in its shell."
            )
        )

        fun defaultTypeMembers(): Map<String, Set<String>> = mapOf(
            "fire" to setOf("charmander", "charmeleon"),
            "water" to setOf("squirtle")
        )
    }
}
