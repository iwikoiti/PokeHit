package com.example.pokehit.integration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.pokehit.FavoritesUseCases
import com.example.pokehit.MainUseCases
import com.example.pokehit.mvi.FavoritesIntent
import com.example.pokehit.mvi.MainIntent
import com.example.pokehit.usecase.ClearCacheUseCase
import com.example.pokehit.usecase.LoadFavoritePokemonsUseCase
import com.example.pokehit.usecase.LoadPokemonPageUseCase
import com.example.pokehit.usecase.ObserveFavoriteIdsUseCase
import com.example.pokehit.usecase.RemoveFavoriteUseCase
import com.example.pokehit.usecase.ToggleFavoriteUseCase
import com.example.pokehit.viewmodel.FavoritesViewModel
import com.example.pokehit.viewmodel.MainViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Интеграция избранного:
 * MainViewModel → ToggleFavoriteUseCase → Room → ObserveFavoriteIdsUseCase → FavoritesViewModel.
 *
 * Используется настоящая Room in-memory БД, поэтому проверяется и запись в БД.
 */
@RunWith(AndroidJUnit4::class)
class FavoritesPipelineTest : PipelineTestBase() {

    @Test
    fun favoriteToggledInMainAppearsInFavoritesAndRemovalClearsDb() {
        runBlocking {
            val mainViewModel = createViewModel(MainViewModel::class.java) {
                MainViewModel(
                    MainUseCases(
                        loadPokemonPage = LoadPokemonPageUseCase(repository),
                        observeFavoriteIds = ObserveFavoriteIdsUseCase(repository),
                        toggleFavorite = ToggleFavoriteUseCase(repository),
                        clearCache = ClearCacheUseCase(repository)
                    )
                )
            }
            val favoritesViewModel = createViewModel(FavoritesViewModel::class.java) {
                FavoritesViewModel(
                    FavoritesUseCases(
                        observeFavoriteIds = ObserveFavoriteIdsUseCase(repository),
                        loadFavoritePokemons = LoadFavoritePokemonsUseCase(repository),
                        toggleFavorite = ToggleFavoriteUseCase(repository),
                        removeFavorite = RemoveFavoriteUseCase(repository)
                    )
                )
            }

            mainViewModel.state.awaitValue {
                !it.isLoading && it.filteredPokemons.size == 3
            }

            // Добавляем покемона из основной вкладки.
            mainViewModel.sendIntent(MainIntent.ToggleFavorite(CHARMANDER_ID))

            val mainWithFavorite = mainViewModel.state.awaitValue {
                CHARMANDER_ID in it.favorites
            }
            assertTrue(CHARMANDER_ID in mainWithFavorite.favorites)

            // Вкладка избранного видит тот же id и подгруженную карточку.
            val favoritesState = favoritesViewModel.state.awaitValue {
                CHARMANDER_ID in it.favoriteIds &&
                        it.favorites.any { pokemon -> pokemon.basicInfo.id == CHARMANDER_ID }
            }
            assertEquals(
                listOf("charmander"),
                favoritesState.favorites.map { it.basicInfo.name }
            )

            // Room действительно сохранила запись.
            assertTrue(database.favoritePokemonDao().isFavorite(CHARMANDER_ID) > 0)

            // Удаляем из вкладки избранного: БД и оба состояния очищаются.
            favoritesViewModel.sendIntent(FavoritesIntent.RemoveFromFavorites(CHARMANDER_ID))

            val mainCleared = mainViewModel.state.awaitValue { it.favorites.isEmpty() }
            val favoritesCleared = favoritesViewModel.state.awaitValue {
                it.favoriteIds.isEmpty() && it.favorites.isEmpty()
            }

            assertTrue(mainCleared.favorites.isEmpty())
            assertTrue(favoritesCleared.favoriteIds.isEmpty())
            assertTrue(favoritesCleared.favorites.isEmpty())
            assertEquals(0, database.favoritePokemonDao().isFavorite(CHARMANDER_ID))
            assertTrue(database.favoritePokemonDao().getAllFavorites().isEmpty())
        }
    }

    private companion object {
        const val CHARMANDER_ID = 4
    }
}
