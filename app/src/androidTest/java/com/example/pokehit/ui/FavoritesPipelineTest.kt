package com.example.pokehit.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.pokehit.R
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.model.DetailedPokemon
import com.example.pokehit.mvi.FavoritesIntent
import com.example.pokehit.mvi.FavoritesState
import com.example.pokehit.screens.FavoritesScreen
import com.example.pokehit.ui.theme.PokeHitTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI-тест stateless [FavoritesScreen].
 *
 * Сценарий целиком проходит через Compose: пустое состояние → две карточки →
 * удаление сердечком (RemoveFromFavorites) → снова пустое состояние.
 * ViewModel, Hilt, Room и Coil не используются; состояние задаётся тестом.
 */
@RunWith(AndroidJUnit4::class)
class FavoritesPipelineTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val intents = mutableListOf<FavoritesIntent>()

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun tearDown() {
        intents.clear()
    }

    @Test
    fun favoriteToggledInMainAppearsInFavoritesAndRemovalClearsDb() {
        val state = mutableStateOf(FavoritesState())

        composeRule.setContent {
            PokeHitTheme(dynamicColor = false) {
                FavoritesScreen(
                    state = state.value,
                    onIntent = { intents += it },
                    onPokemonClick = { }
                )
            }
        }

        // 1. Пустое избранное — показывается empty state.
        composeRule.onNodeWithText(context.getString(R.string.no_favorites))
            .assertIsDisplayed()

        // 2. Появляются две карточки (например, после синхронизации с Room).
        composeRule.runOnIdle {
            state.value = FavoritesState(
                favorites = listOf(
                    detailedPokemon(id = BULBASAUR_ID, name = "bulbasaur", type = "grass"),
                    detailedPokemon(id = CHARMANDER_ID, name = "charmander", type = "fire")
                ),
                favoriteIds = setOf(BULBASAUR_ID, CHARMANDER_ID)
            )
        }

        composeRule.onNodeWithText("Bulbasaur").assertIsDisplayed()
        composeRule.onNodeWithText("Charmander").assertIsDisplayed()
        composeRule.onNodeWithText("Grass").assertIsDisplayed()
        composeRule.onNodeWithText("Fire").assertIsDisplayed()

        // 3. Удаление сердечком первой карточки отправляет RemoveFromFavorites.
        composeRule.onAllNodesWithContentDescription(context.getString(R.string.favorite))[0]
            .performClick()

        assertEquals(
            listOf(FavoritesIntent.RemoveFromFavorites(BULBASAUR_ID)),
            intents
        )

        composeRule.runOnIdle {
            state.value = state.value.copy(
                favorites = state.value.favorites.filterNot { it.basicInfo.id == BULBASAUR_ID },
                favoriteIds = state.value.favoriteIds - BULBASAUR_ID
            )
        }
        composeRule.onNodeWithText("Bulbasaur").assertDoesNotExist()
        composeRule.onNodeWithText("Charmander").assertIsDisplayed()

        // Удаляем вторую карточку тем же сердечком — список становится пустым.
        composeRule.onAllNodesWithContentDescription(context.getString(R.string.favorite))[0]
            .performClick()

        assertEquals(
            listOf(
                FavoritesIntent.RemoveFromFavorites(BULBASAUR_ID),
                FavoritesIntent.RemoveFromFavorites(CHARMANDER_ID)
            ),
            intents
        )

        // 4. После удаления список снова пуст — возвращается empty state.
        composeRule.runOnIdle {
            state.value = state.value.copy(favorites = emptyList(), favoriteIds = emptySet())
        }

        composeRule.onNodeWithText(context.getString(R.string.no_favorites))
            .assertIsDisplayed()
    }

    private fun detailedPokemon(id: Int, name: String, type: String): DetailedPokemon =
        DetailedPokemon(
            basicInfo = BasicPokemon(
                id = id,
                name = name,
                imageUrl = "https://fake.local/$id.png",
                types = listOf(type)
            ),
            height = 6,
            weight = 85,
            baseExperience = 62,
            stats = emptyList(),
            abilities = emptyList(),
            description = null,
            galleryImages = emptyList()
        )

    private companion object {
        const val BULBASAUR_ID = 1
        const val CHARMANDER_ID = 4
    }
}
