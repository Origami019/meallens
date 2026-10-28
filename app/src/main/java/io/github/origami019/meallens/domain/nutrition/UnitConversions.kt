package io.github.origami019.meallens.domain.nutrition

object UnitConversions {
    const val POUND_TO_KG = 0.45359237
    const val INCH_TO_CM = 2.54

    fun poundsToKilograms(pounds: Double): Double = pounds * POUND_TO_KG

    fun inchesToCentimeters(inches: Double): Double = inches * INCH_TO_CM

    fun kilogramsToPounds(kilograms: Double): Double = kilograms / POUND_TO_KG

    fun centimetersToInches(centimeters: Double): Double = centimeters / INCH_TO_CM
}
