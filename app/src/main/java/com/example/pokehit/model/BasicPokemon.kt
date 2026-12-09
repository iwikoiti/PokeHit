package com.example.pokehit.model

data class BasicPokemon(
    val id: Int,
    val name: String,
    val imageUrl: String,
    val types: List<String>,
    // Заполняется, когда ответ PokeAPI уже содержит характеристики.
    // Нужен для фильтра по росту, весу и базовым статам.
    val metrics: PokemonMetrics? = null
)
