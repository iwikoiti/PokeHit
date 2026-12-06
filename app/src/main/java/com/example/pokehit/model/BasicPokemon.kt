package com.example.pokehit.model

data class BasicPokemon(
    val id: Int,
    val name: String,
    val imageUrl: String,
    val types: List<String>
)
