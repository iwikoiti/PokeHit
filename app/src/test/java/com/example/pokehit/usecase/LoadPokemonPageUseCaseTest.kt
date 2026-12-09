package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.model.PokemonPage
import com.example.pokehit.model.StatField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Доменные правила пагинации каталога: нормализация входа и постобработка ответа.
 * Репозиторий подменён [FakePokemonRepository], сеть PokeAPI не используется.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LoadPokemonPageUseCaseTest {

    private lateinit var repository: FakePokemonRepository
    private lateinit var useCase: LoadPokemonPageUseCase

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository = FakePokemonRepository()
        useCase = LoadPokemonPageUseCase(repository)
    }

    @After
    fun tearDown() {
        // Сбрасываем состояние фейкового репозитория (замена Room) и диспетчер.
        repository.reset()
        Dispatchers.resetMain()
    }

    @Test
    fun normalizesLimitOffsetQueryAndTypes() = runTest {
        repository.pageResult =
            ApiResult.Success(PokemonPage(items = emptyList(), hasMore = false))

        useCase(
            limit = 0,                 // ниже минимума → 1
            offset = -10,              // отрицательный → 0
            query = "   PiKaChU   ",   // обрезаются пробелы
            types = setOf(" Fire ", "", "WATER", "water"), // → {fire, water}
            filters = emptyMap()
        )

        assertEquals(1, repository.lastLimit)
        assertEquals(0, repository.lastOffset)
        assertEquals("PiKaChU", repository.lastQuery)
        assertEquals(setOf("fire", "water"), repository.lastTypes)

        useCase(
            limit = 1000,                       // выше максимума → 100
            offset = 7,
            query = "  " + "a".repeat(100),     // длиннее лимита → 64 символа
            types = emptySet(),
            filters = emptyMap()
        )

        assertEquals(100, repository.lastLimit)
        assertEquals(7, repository.lastOffset)
        assertEquals(64, repository.lastQuery.length)
        assertTrue(repository.lastTypes.isEmpty())
    }

    @Test
    fun dropsInvertedRangesAndDeduplicatesItems() = runTest {
        val bulbasaur = BasicPokemon(
            id = 1,
            name = "bulbasaur",
            imageUrl = "https://example.test/1.png",
            types = listOf("grass")
        )
        val ivysaur = BasicPokemon(
            id = 2,
            name = "ivysaur",
            imageUrl = "https://example.test/2.png",
            types = listOf("grass")
        )
        repository.pageResult = ApiResult.Success(
            PokemonPage(
                items = listOf(bulbasaur, ivysaur, bulbasaur), // дубль по id
                hasMore = true
            )
        )

        val result = useCase(
            limit = 20,
            offset = 0,
            query = "",
            types = emptySet(),
            filters = mapOf(
                StatField.HP to 100..10,   // перевёрнутый диапазон → отбрасывается
                StatField.SPEED to 10..100 // корректный → остаётся
            )
        )

        assertEquals(
            mapOf(StatField.SPEED to 10..100),
            repository.lastFilters
        )

        val page = (result as ApiResult.Success).data
        assertEquals(listOf(1, 2), page.items.map { it.id })
        assertTrue(page.hasMore)
    }
}
