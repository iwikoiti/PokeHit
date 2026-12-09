package com.example.pokehit.model

/**
 * Характеристики, по которым можно ограничить каталог диапазоном значений.
 *
 * Значения хранятся в тех же единицах, что и в PokeAPI: рост — дециметры,
 * вес — гектограммы, остальное — очки характеристики.
 */
enum class StatField(
    val apiStatName: String?,
    val minValue: Int,
    val maxValue: Int
) {
    HEIGHT(null, 0, 1000),
    WEIGHT(null, 0, 10000),
    BASE_EXPERIENCE(null, 0, 1000),
    HP("hp", 0, 255),
    ATTACK("attack", 0, 255),
    DEFENSE("defense", 0, 255),
    SPECIAL_ATTACK("special-attack", 0, 255),
    SPECIAL_DEFENSE("special-defense", 0, 255),
    SPEED("speed", 0, 255);

    val fullRange: IntRange
        get() = minValue..maxValue
}

/** Набор выбранных диапазонов: поле характеристики → допустимые значения. */
typealias StatFilters = Map<StatField, IntRange>

/**
 * Физические и базовые характеристики покемона.
 *
 * [stats] — значения базовых характеристик по именам из PokeAPI
 * (`hp`, `attack`, `defense`, `special-attack`, `special-defense`, `speed`).
 */
data class PokemonMetrics(
    val height: Int,
    val weight: Int,
    val baseExperience: Int?,
    val stats: Map<String, Int>
)

/** Значение характеристики для сравнения с выбранным диапазоном. */
fun PokemonMetrics.valueFor(field: StatField): Int? = when (field) {
    StatField.HEIGHT -> height
    StatField.WEIGHT -> weight
    StatField.BASE_EXPERIENCE -> baseExperience
    else -> field.apiStatName?.let(stats::get)
}

/**
 * Проверяет, попадает ли покемон во все выбранные диапазоны.
 *
 * Диапазоны пересекаются (пересечение множеств): покемон проходит фильтр,
 * только если подходит под каждый из них одновременно.
 */
fun PokemonMetrics.matchesAll(filters: StatFilters): Boolean {
    if (filters.isEmpty()) return true
    return filters.all { (field, range) ->
        valueFor(field)?.let { it in range } == true
    }
}
