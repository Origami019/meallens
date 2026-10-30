package io.github.origami019.meallens.domain.ai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonExtractorTest {
    @Test
    fun extractsFencedJson() {
        val result = JsonExtractor.extractObject(
            """
            ```json
            {"name":"番茄炒蛋","kcal":280}
            ```
            """.trimIndent(),
        )

        assertEquals("番茄炒蛋", result.getString("name"))
        assertEquals(280, result.getInt("kcal"))
    }

    @Test
    fun extractsJsonSurroundedByProse() {
        val result = JsonExtractor.extractObject(
            """分析结果如下：{"items":[{"name":"米饭"}]} 希望有帮助""",
        )

        assertEquals("米饭", result.getJSONArray("items").getJSONObject(0).getString("name"))
    }

    @Test
    fun missingObjectThrowsInvalidResponse() {
        val error = runCatching { JsonExtractor.extractObject("not json") }.exceptionOrNull()

        assertTrue(error is AppError.InvalidResponse)
    }

    @Test
    fun brokenJsonThrowsInvalidResponse() {
        val error = runCatching { JsonExtractor.extractObject("""{"a": }""") }.exceptionOrNull()

        assertTrue(error is AppError.InvalidResponse)
    }

    @Test
    fun flexibleNumbersAcceptStringsAndBlankValues() {
        val json = JSONObject("""{"grams":"180","empty":"","bad":"abc"}""")

        assertEquals(180.0, JsonExtractor.optDouble(json, "grams")!!, 0.001)
        assertNull(JsonExtractor.optDouble(json, "empty"))
        assertNull(JsonExtractor.optDouble(json, "bad"))
    }

    @Test
    fun blankStringIsNull() {
        val json = JSONObject("""{"name":"  "}""")

        assertNull(JsonExtractor.optString(json, "name"))
    }
}
