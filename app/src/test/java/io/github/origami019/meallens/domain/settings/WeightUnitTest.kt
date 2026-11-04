package io.github.origami019.meallens.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class WeightUnitTest {
    @Test
    fun kilogramsRoundTrip() {
        assertEquals(68.0, WeightUnit.KG.fromKg(68.0), 0.0001)
        assertEquals(68.0, WeightUnit.KG.toKg(68.0), 0.0001)
    }

    @Test
    fun jinIsDoubleKilograms() {
        assertEquals(136.0, WeightUnit.JIN.fromKg(68.0), 0.0001)
        assertEquals(68.0, WeightUnit.JIN.toKg(136.0), 0.0001)
    }

    @Test
    fun inputRangesMatchUnit() {
        assertEquals(30.0, WeightUnit.KG.inputRange().start, 0.0001)
        assertEquals(250.0, WeightUnit.KG.inputRange().endInclusive, 0.0001)
        assertEquals(60.0, WeightUnit.JIN.inputRange().start, 0.0001)
        assertEquals(500.0, WeightUnit.JIN.inputRange().endInclusive, 0.0001)
    }
}
