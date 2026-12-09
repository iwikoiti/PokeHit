package com.example.pokehit.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.pokehit.R
import com.example.pokehit.model.BasicPokemon
import com.example.pokehit.mvi.MainIntent
import com.example.pokehit.mvi.MainState
import com.example.pokehit.screens.MainScreen
import com.example.pokehit.ui.theme.PokeHitTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI-тест stateless [MainScreen] на Compose-тестовом правиле.
 *
 * ViewModel, Hilt и Coil не участвуют: экран получает готовый [MainState],
 * а тест проверяет тексты, семантику и отправленные [MainIntent]/колбэки.
 * Картинки не загружаются — проверяется только семантика AsyncImage.
 */
@RunWith(AndroidJUnit4::class)
class MainScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val intents = mutableListOf<MainIntent>()
    private val openedIds = mutableListOf<Int>()
    private var filterClicked = false

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun tearDown() {
        intents.clear()
        openedIds.clear()
        filterClicked = false
    }

    @Test
    fun listSearchAndHeartEmitIntents() {
        composeRule.setContent {
            PokeHitTheme(dynamicColor = false) {
                MainScreen(
                    state = MainState(
                        filteredPokemons = listOf(
                            BasicPokemon(
                                id = BULBASAUR_ID,
                                name = "bulbasaur",
                                imageUrl = "https://fake.local/1.png",
                                types = listOf("grass", "poison")
                            ),
                            BasicPokemon(
                                id = CHARMANDER_ID,
                                name = "charmander",
                                imageUrl = "https://fake.local/4.png",
                                types = listOf("fire")
                            )
                        ),
                        allPokemons = emptyList()
                    ),
                    onIntent = { intents += it },
                    onPokemonClick = { openedIds += it },
                    onFilterClick = { filterClicked = true }
                )
            }
        }

        // Имена отображаются в отформатированном виде, типы — как чипы.
        composeRule.onNodeWithText("Bulbasaur").assertIsDisplayed()
        composeRule.onNodeWithText("Charmander").assertIsDisplayed()
        composeRule.onNodeWithText("Grass").assertIsDisplayed()
        composeRule.onNodeWithText("Poison").assertIsDisplayed()
        composeRule.onNodeWithText("Fire").assertIsDisplayed()

        // Поиск: ввод текста уходит в MainIntent.UpdateSearchQuery.
        // В landscape-ветке поиск сначала разворачивается иконкой.
        if (composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty()) {
            composeRule.onNodeWithContentDescription(context.getString(R.string.search))
                .performClick()
        }
        composeRule.onNode(hasSetTextAction()).performTextInput("char")

        val searchIntent = intents.filterIsInstance<MainIntent.UpdateSearchQuery>().lastOrNull()
        assertEquals("char", searchIntent?.query)

        // Сердечко первой карточки отправляет ToggleFavorite с её id.
        composeRule.onAllNodesWithContentDescription(context.getString(R.string.favorite))[0]
            .performClick()
        assertTrue(MainIntent.ToggleFavorite(BULBASAUR_ID) in intents)

        // Кнопка фильтра вызывает отдельный колбэк.
        composeRule.onNodeWithContentDescription(context.getString(R.string.filter))
            .performClick()
        assertTrue(filterClicked)

        // Клик по строке открывает карточку покемона, а не отправляет Intent.
        composeRule.onNodeWithText("Charmander").performClick()
        assertEquals(listOf(CHARMANDER_ID), openedIds)
    }

    private companion object {
        const val BULBASAUR_ID = 1
        const val CHARMANDER_ID = 4
    }
}
