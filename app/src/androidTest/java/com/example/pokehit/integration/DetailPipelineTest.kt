package com.example.pokehit.integration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.pokehit.DetailUseCases
import com.example.pokehit.mvi.DetailIntent
import com.example.pokehit.usecase.LoadPokemonDetailsUseCase
import com.example.pokehit.usecase.ObserveFavoriteIdsUseCase
import com.example.pokehit.usecase.ToggleFavoriteUseCase
import com.example.pokehit.viewmodel.DetailViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Интеграция карточки покемона:
 * DetailViewModel → LoadPokemonDetailsUseCase → PokemonRepositoryImpl (+ Room для избранного).
 *
 * Проверяет маппинг DTO → DetailedPokemon → DetailState, синхронизацию избранного
 * через Room и ошибку домена на невалидном id.
 */
@RunWith(AndroidJUnit4::class)
class DetailPipelineTest : PipelineTestBase() {

    @Test
    fun detailStateLoadsMappedPokemonAndTracksFavorite() {
        runBlocking {
            val viewModel = createViewModel(DetailViewModel::class.java) {
                DetailViewModel(
                    DetailUseCases(
                        loadPokemonDetails = LoadPokemonDetailsUseCase(repository),
                        toggleFavorite = ToggleFavoriteUseCase(repository),
                        observeFavoriteIds = ObserveFavoriteIdsUseCase(repository)
                    )
                )
            }

            // 1. Карточка маппится из ответа фейкового API.
            viewModel.sendIntent(DetailIntent.LoadPokemon(CHARMANDER_ID))
            val loaded = viewModel.state.awaitValue {
                !it.isLoading && it.pokemon != null
            }
            val pokemon = requireNotNull(loaded.pokemon)

            assertEquals("charmander", pokemon.basicInfo.name)
            assertEquals(listOf("fire"), pokemon.basicInfo.types)
            assertTrue(pokemon.basicInfo.imageUrl.isNotBlank())
            assertEquals(6, pokemon.height)
            assertEquals(85, pokemon.weight)
            assertEquals(62, pokemon.baseExperience)
            assertEquals(6, pokemon.stats.size)
            assertEquals(listOf("blaze"), pokemon.abilities)
            assertEquals("A flame burns on the tip of its tail.", pokemon.description)
            assertTrue(pokemon.galleryImages.isNotEmpty())

            // 2. Избранное синхронизируется: Room → ObserveFavoriteIdsUseCase → state.
            viewModel.sendIntent(DetailIntent.ToggleFavorite(CHARMANDER_ID))
            val favoriteState = viewModel.state.awaitValue { it.isFavorite }

            assertTrue(favoriteState.isFavorite)
            assertTrue(database.favoritePokemonDao().isFavorite(CHARMANDER_ID) > 0)

            // 3. Невалидный id отсекается use case'ом до обращения к API.
            val apiCallsBefore = api.pokemonCalls
            viewModel.sendIntent(DetailIntent.LoadPokemon(INVALID_ID))
            // Флаг избранного обновляется из Room-флоу асинхронно, поэтому ждём
            // и ошибку, и синхронизированный (уже false) признак избранного.
            val invalid = viewModel.state.awaitValue {
                !it.isLoading && it.error != null && !it.isFavorite
            }

            assertNotNull(invalid.error)
            assertTrue(invalid.error!!.contains("Invalid pokemon id"))
            assertFalse(invalid.isFavorite)
            assertEquals(apiCallsBefore, api.pokemonCalls)
        }
    }

    private companion object {
        const val CHARMANDER_ID = 4
        const val INVALID_ID = 0
    }
}
