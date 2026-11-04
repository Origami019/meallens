package io.github.origami019.meallens.domain.settings

/**
 * Display unit for weight. All stored data stays in kilograms.
 */
enum class WeightUnit(
    val label: String,
    val symbol: String,
) {
    KG("公斤", "kg"),
    JIN("斤", "斤"),
    ;

    fun fromKg(kg: Double): Double = when (this) {
        KG -> kg
        JIN -> kg * 2.0
    }

    fun toKg(value: Double): Double = when (this) {
        KG -> value
        JIN -> value / 2.0
    }

    fun inputRange(): ClosedFloatingPointRange<Double> = when (this) {
        KG -> 30.0..250.0
        JIN -> 60.0..500.0
    }
}
