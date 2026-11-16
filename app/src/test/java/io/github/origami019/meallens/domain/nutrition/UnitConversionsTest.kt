package io.github.origami019.meallens.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test

class UnitConversionsTest {

    @Test
    fun poundsAndKilogramsRoundTrip() {
        assertEquals(70.0, UnitConversions.poundsToKilograms(154.3235835), 0.001)
        assertEquals(154.3235835, UnitConversions.kilogramsToPounds(70.0), 0.001)
    }

    @Test
    fun inchesAndCentimetersRoundTrip() {
        assertEquals(175.0, UnitConversions.inchesToCentimeters(68.8976378), 0.001)
        assertEquals(68.8976378, UnitConversions.centimetersToInches(175.0), 0.001)
    }

    @Test
    fun zeroStaysZero() {
        assertEquals(0.0, UnitConversions.poundsToKilograms(0.0), 0.0)
        assertEquals(0.0, UnitConversions.inchesToCentimeters(0.0), 0.0)
    }
}
