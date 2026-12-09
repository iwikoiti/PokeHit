package com.example.pokehit.integration

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.pokehit.database.AppDatabase
import com.example.pokehit.repository.PokemonRepositoryImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before

/**
 * Общая инфраструктура интеграционных тестов data → domain → view.
 *
 * - [FakeApiService] заменяет сеть PokeAPI;
 * - [database] — настоящая Room in-memory БД (никаких моков);
 * - [repository] — боевой [PokemonRepositoryImpl];
 * - ViewModel'и создаются через [ViewModelStore], чтобы в `@After` отменить
 *   их `viewModelScope` (очистка корутин/диспетчера).
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class PipelineTestBase {

    protected lateinit var api: FakeApiService
    protected lateinit var database: AppDatabase
    protected lateinit var repository: PokemonRepositoryImpl

    private val viewModelStore = ViewModelStore()

    @Before
    fun createPipeline() {
        Dispatchers.setMain(UnconfinedTestDispatcher())

        api = FakeApiService()
        database = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()
        repository = PokemonRepositoryImpl(api, database)
    }

    @After
    fun tearDownPipeline() {
        // Отменяет viewModelScope (коллекторы Room/StateFlow) до закрытия БД.
        viewModelStore.clear()
        database.close()
        api.reset()
        Dispatchers.resetMain()
    }

    /**
     * Создаёт ViewModel через общий [ViewModelStore], поэтому `onCleared()`
     * гарантированно вызовется в `@After`.
     */
    protected fun <VM : ViewModel> createViewModel(
        modelClass: Class<VM>,
        create: () -> VM
    ): VM {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
        }
        return ViewModelProvider(viewModelStore, factory)[modelClass]
    }

    /**
     * Ждёт, пока [StateFlow] примет значение, удовлетворяющее [predicate].
     * Реальный таймаут (не виртуальное время), т.к. Room работает на своих потоках.
     */
    protected suspend fun <T> StateFlow<T>.awaitValue(
        predicate: (T) -> Boolean
    ): T = withTimeout(AWAIT_TIMEOUT_MS) { first(predicate) }

    private companion object {
        const val AWAIT_TIMEOUT_MS = 15_000L
    }
}
