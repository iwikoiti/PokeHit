package com.example.pokehit.model

import java.util.Locale

private val specialPokemonNames = mapOf(
    "mr-mime" to "Mr. Mime",
    "mime-jr" to "Mime Jr.",
    "mr-rime" to "Mr. Rime",
    "nidoran-f" to "Nidoran ♀",
    "nidoran-m" to "Nidoran ♂",
    "farfetchd" to "Farfetch'd",
    "sirfetchd" to "Sirfetch'd",
    "type-null" to "Type: Null",
    "jangmo-o" to "Jangmo-o",
    "hakamo-o" to "Hakamo-o",
    "kommo-o" to "Kommo-o",
    "ho-oh" to "Ho-Oh",
    "porygon-z" to "Porygon-Z",
    "wo-chien" to "Wo-Chien",
    "chien-pao" to "Chien-Pao",
    "ting-lu" to "Ting-Lu",
    "chi-yu" to "Chi-Yu"
)

fun String.toPokemonDisplayName(): String {
    if (isBlank()) return this

    specialPokemonNames[lowercase(Locale.ROOT)]?.let { return it }

    return split('-', '_')
        .filter { it.isNotBlank() }
        .joinToString(" ") { part ->
            part.replaceFirstChar { char ->
                if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString()
            }
        }
}
