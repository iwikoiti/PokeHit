package com.example.pokehit.usecase

import com.example.pokehit.api.ApiResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Проверяет три ветки сценария избранного: невалидный id, добавление, удаление.
 * Проверка Mutex/параллельности намеренно не выполняется.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ToggleFavoriteUseCaseTest {

    private lateinit var repository: FakePokemonRepository
    private lateinit var useCase: ToggleFavoriteUseCase

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository = FakePokemonRepository()
        useCase = ToggleFavoriteUseCase(repository)
    }

    @After
    fun tearDown() {
        repository.reset()
        Dispatchers.resetMain()
    }

    @Test
    fun addsOrRemovesFavoriteAndRejectsInvalidId() = runTest {
        // id ≤ 0 — ошибка, репозиторий не должен вызываться вовсе.
        listOf(0, -5).forEach { invalidId ->
            val result = useCase(invalidId)
            assertTrue(result is ApiResult.Error)
        }
        assertEquals(0, repository.isFavoriteCalls)
        assertEquals(0, repository.addCalls)
        assertEquals(0, repository.removeCalls)

        // Покемона нет в избранном → добавление.
        repository.favoriteIds.clear()
        val added = useCase(25)

        assertTrue(added is ApiResult.Success)
        assertEquals(1, repository.isFavoriteCalls)
        assertEquals(1, repository.addCalls)
        assertEquals(0, repository.removeCalls)
        assertTrue(25 in repository.favoriteIds)

        // Покемон уже в избранном → удаление.
        repository.favoriteIds += 25
        val removed = useCase(25)

        assertTrue(removed is ApiResult.Success)
        assertEquals(2, repository.isFavoriteCalls)
        assertEquals(1, repository.addCalls)
        assertEquals(1, repository.removeCalls)
        assertFalse(25 in repository.favoriteIds)
    }
}
