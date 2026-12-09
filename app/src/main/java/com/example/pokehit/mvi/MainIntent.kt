package com.example.pokehit.mvi

import com.example.pokehit.model.StatFilters

sealed class MainIntent {
    object LoadPokemons : MainIntent()

    // пагинация при скролле
    object LoadNextPage : MainIntent()

    // Добавить/удалить из избранного
    data class ToggleFavorite(val pokemonId: Int) : MainIntent()

    // Обновить поисковый запрос
    data class UpdateSearchQuery(val query: String) : MainIntent()

    // Обновить выбранные типы для фильтрации
    data class UpdateSelectedTypes(val types: Set<String>) : MainIntent()

    // Применить диапазоны характеристик и закрыть панель фильтров
    data class ApplyStatFilters(val filters: StatFilters) : MainIntent()

    // Сбросить все фильтры
    object ResetFilters : MainIntent()

    // Ручное обновление
    object Refresh : MainIntent()

    object OpenFilterSheet : MainIntent()

    object CloseFilterSheet : MainIntent()

}