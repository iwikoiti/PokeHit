package com.example.pokehit.model

data class PokemonPage(
    val items: List<BasicPokemon>,
    val hasMore: Boolean
)
