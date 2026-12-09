package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.model.DetailedPokemon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Доменные правила списка избранного: уникальность по id и сортировка по имени
 * без учёта регистра. Репозиторий подменён, сеть и Room не используются.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LoadFavoritePokemonsUseCaseTest {

    private lateinit var repository: FakePokemonRepository
    private lateinit var useCase: LoadFavoritePokemonsUseCase

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository = FakePokemonRepository()
        useCase = LoadFavoritePokemonsUseCase(repository)
    }

    @After
    fun tearDown() {
        repository.reset()
        Dispatchers.resetMain()
    }

    @Test
    fun deduplicatesAndSortsFavoritesByName() = runTest {
        val zubat = detailedPokemon(id = 41, name = "zubat")
        val abra = detailedPokemon(id = 63, name = "Abra")
        val abraDuplicate = detailedPokemon(id = 63, name = "abra") // дубль по id
        val bulbasaur = detailedPokemon(id = 1, name = "bulbasaur")

        repository.favoritesResult = ApiResult.Success(
            listOf(zubat, abra, abraDuplicate, bulbasaur)
        )

        val result = useCase()

        val favorites = (result as ApiResult.Success).data
        assertEquals(3, favorites.size)
        assertEquals(
            listOf("Abra", "bulbasaur", "zubat"),
            favorites.map { it.basicInfo.name }
        )
        assertEquals(listOf(63, 1, 41), favorites.map { it.basicInfo.id })
    }

    private fun detailedPokemon(id: Int, name: String): DetailedPokemon = DetailedPokemon(
        basicInfo = BasicPokemon(
            id = id,
            name = name,
            imageUrl = "https://example.test/$id.png",
            types = emptyList()
        ),
        height = 10,
        weight = 100,
        baseExperience = 64,
        stats = emptyList(),
        abilities = emptyList(),
        description = null,
        galleryImages = emptyList()
    )
}
