package com.example.pokehit.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Проверяет доменное правило фильтрации каталога по диапазонам характеристик.
 */
class PokemonMetricsTest {

    private fun pokemon(
        height: Int,
        weight: Int,
        baseExperience: Int?,
        hp: Int = 50,
        attack: Int = 50,
        defense: Int = 50,
        specialAttack: Int = 50,
        specialDefense: Int = 50,
        speed: Int = 50
    ): PokemonMetrics = PokemonMetrics(
        height = height,
        weight = weight,
        baseExperience = baseExperience,
        stats = mapOf(
            "hp" to hp,
            "attack" to attack,
            "defense" to defense,
            "special-attack" to specialAttack,
            "special-defense" to specialDefense,
            "speed" to speed
        )
    )

    @Test
    fun matchesAll_intersectsAllSelectedRanges() {
        val filters: StatFilters = mapOf(
            StatField.HEIGHT to 7..20,   // дециметры
            StatField.WEIGHT to 60..200, // гектограммы
            StatField.HP to 40..120,
            StatField.SPEED to 70..150
        )

        val fitsAllRanges = pokemon(
            height = 10, weight = 90, baseExperience = 64, hp = 60, speed = 90
        )
        val tooShort = pokemon(
            height = 5, weight = 90, baseExperience = 64, hp = 60, speed = 90
        )
        val tooHeavy = pokemon(
            height = 10, weight = 500, baseExperience = 64, hp = 60, speed = 90
        )
        val hpOutOfRange = pokemon(
            height = 10, weight = 90, baseExperience = 64, hp = 10, speed = 90
        )
        val tooSlow = pokemon(
            height = 10, weight = 90, baseExperience = 64, hp = 60, speed = 10
        )

        assertTrue(fitsAllRanges.matchesAll(filters))

        // Любой промах хотя бы по одному диапазону — покемон не проходит фильтр.
        assertFalse(tooShort.matchesAll(filters))
        assertFalse(tooHeavy.matchesAll(filters))
        assertFalse(hpOutOfRange.matchesAll(filters))
        assertFalse(tooSlow.matchesAll(filters))
    }
}
