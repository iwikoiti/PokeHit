package com.example.pokehit.api

import com.google.gson.annotations.SerializedName

data class PokemonTypeResponse(
    @SerializedName("pokemon")
    val pokemon: List<PokemonTypeSlot>
)

data class PokemonTypeSlot(
    @SerializedName("pokemon")
    val pokemon: PokemonTypeEntry
)

data class PokemonTypeEntry(
    @SerializedName("name")
    val name: String,
    @SerializedName("url")
    val url: String
)
