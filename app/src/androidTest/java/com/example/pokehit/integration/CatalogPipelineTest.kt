package com.example.pokehit.integration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.pokehit.MainUseCases
import com.example.pokehit.model.StatField
import com.example.pokehit.mvi.MainIntent
import com.example.pokehit.usecase.ClearCacheUseCase
import com.example.pokehit.usecase.LoadPokemonPageUseCase
import com.example.pokehit.usecase.ObserveFavoriteIdsUseCase
import com.example.pokehit.usecase.ToggleFavoriteUseCase
import com.example.pokehit.viewmodel.MainViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Интеграция data → domain → view для каталога:
 * FakeApiService → PokemonRepositoryImpl → LoadPokemonPageUseCase → MainViewModel.
 *
 * Проверяет, что фильтры типа и характеристик реально доходят до MainState.
 */
@RunWith(AndroidJUnit4::class)
class CatalogPipelineTest : PipelineTestBase() {

    @Test
    fun filteredCatalogReachesMainState() {
        runBlocking {
            val viewModel = createViewModel(MainViewModel::class.java) {
                MainViewModel(
                    MainUseCases(
                        loadPokemonPage = LoadPokemonPageUseCase(repository),
                        observeFavoriteIds = ObserveFavoriteIdsUseCase(repository),
                        toggleFavorite = ToggleFavoriteUseCase(repository),
                        clearCache = ClearCacheUseCase(repository)
                    )
                )
            }

            // 1. Стартовая страница — весь фейковый каталог.
            val initial = viewModel.state.awaitValue {
                !it.isLoading && it.filteredPokemons.size == 3
            }
            assertEquals(
                listOf("charmander", "charmeleon", "squirtle"),
                initial.filteredPokemons.map { it.name }
            )

            // 2. Фильтр по типу fire проходит через repository и use case.
            viewModel.sendIntent(MainIntent.UpdateSelectedTypes(setOf("fire")))
            val byType = viewModel.state.awaitValue {
                !it.isLoading &&
                        it.filteredPokemons.map { pokemon -> pokemon.name } ==
                        listOf("charmander", "charmeleon")
            }
            assertEquals(setOf("fire"), byType.selectedTypes)

            // 3. Стат-фильтр speed 60..70 пересекается с типом fire:
            // charmeleon (speed 80) должен отсеяться.
            viewModel.sendIntent(MainIntent.ApplyStatFilters(mapOf(StatField.SPEED to 60..70)))
            val filtered = viewModel.state.awaitValue {
                !it.isLoading && it.filteredPokemons.size == 1 && !it.hasMorePages
            }

            assertEquals(
                listOf("charmander"),
                filtered.filteredPokemons.map { it.name }
            )
            assertEquals(
                mapOf(StatField.SPEED to 60..70),
                filtered.statFilters
            )
            assertTrue(filtered.favorites.isEmpty())
        }
    }
}
