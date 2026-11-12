package io.github.origami019.meallens.data.backup

import io.github.origami019.meallens.data.local.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupDeserializerTest {
    @Test
    fun emptyTablesProduceEmptySnapshot() {
        val tables = BackupDeserializer.parse("""{"schemaVersion":4,"tables":{}}""")

        assertNull(tables.userProfile)
        assertTrue(tables.weightLogs.isEmpty())
        assertEquals(0, tables.counts().values.sum())
    }

    @Test
    fun parsesProfileAndWeight() {
        val json = """
            {"schemaVersion":4,"tables":{
              "user_profile":[{"id":1,"sex":"FEMALE","birthYear":1998,"heightCm":175.0,
                "currentWeightKg":70.0,"targetWeightKg":65.0,"activityLevel":"LIGHT","pace":"STANDARD"}],
              "weight_log":[{"id":7,"date":"2026-11-06","weightKg":69.8,"createdAt":100}]
            }}
        """.trimIndent()

        val tables = BackupDeserializer.parse(json)

        assertEquals(Sex.FEMALE, tables.userProfile?.sex)
        assertEquals(175.0, tables.userProfile?.heightCm ?: 0.0, 0.001)
        assertEquals(1, tables.weightLogs.size)
        assertEquals("2026-11-06", tables.weightLogs.single().date)
        assertEquals(69.8, tables.weightLogs.single().weightKg, 0.001)
    }
}
