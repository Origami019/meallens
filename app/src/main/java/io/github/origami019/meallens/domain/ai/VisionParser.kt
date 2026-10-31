package io.github.origami019.meallens.domain.ai

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

object VisionParser {
    private const val LOW_CONFIDENCE = 0.45

    fun parse(raw: String, allergies: Set<String> = emptySet()): VisionOutcome =
        parse(JsonExtractor.extractObject(raw), allergies)

    fun parse(root: JSONObject, allergies: Set<String> = emptySet()): VisionOutcome {
        if (!root.optBoolean("is_food", true)) return VisionOutcome.NotFood

        val dishName = root.optString("dish_name").trim().ifBlank { "这餐" }
        val confidence = (root.number("confidence", 0.5) ?: 0.5).coerceIn(0.0, 1.0)
        val uncertainties = root.strings("uncertainties")
        val questions = root.strings("questions").toMutableList()
        val modelTotal = root.optJSONObject("total")
        val modelKcal = modelTotal?.number("kcal")
        val parsedItems = parseItems(root.optJSONArray("items"))

        var items = parsedItems
        if (items.isEmpty() && modelKcal != null && modelKcal > 0) {
            items = listOf(
                VisionItem(
                    name = "整餐",
                    grams = 0.0,
                    kcal = modelKcal,
                    proteinG = modelTotal?.number("protein_g") ?: 0.0,
                    fatG = modelTotal?.number("fat_g") ?: 0.0,
                    carbG = modelTotal?.number("carb_g") ?: 0.0,
                    confidence = confidence,
                ),
            )
        }
        if (items.isEmpty()) {
            throw AppError.InvalidResponse("模型没有返回可用的食物项")
        }

        var capped = false
        if (items.size > 20) {
            items = items.sortedByDescending { it.kcal }.take(20)
            capped = true
        }

        val itemKcal = items.sumOf { it.kcal }
        val totalKcal = itemKcal.roundToInt().coerceAtLeast(0)
        if (totalKcal <= 0) {
            throw AppError.InvalidResponse("模型返回的热量为 0，请重试")
        }

        val protein = items.sumOf { it.proteinG }
        val fat = items.sumOf { it.fatG }
        val carb = items.sumOf { it.carbG }

        val notes = uncertainties.toMutableList()
        if (modelKcal == null) {
            notes += "已按分项重算总热量"
        } else if (abs(modelKcal - itemKcal) > itemKcal * 0.15) {
            notes += "已按分项重算总热量"
        }
        if (capped) notes += "分项超过 20 项，已保留热量最高的 20 项"

        val abnormal = totalKcal < 20 || totalKcal > 3000
        if (abnormal) {
            notes += "热量合计为 $totalKcal kcal，数值异常，请核对份量或重新拍摄"
            if (questions.none { it.contains("份量") }) {
                questions += "总热量看起来不太合理，能否补拍或说明份量？"
            }
        }

        val range = root.optJSONObject("range")
        val rangeLow = range?.number("kcal_low")?.let(::roundTo10)
        val rangeHigh = range?.number("kcal_high")?.let(::roundTo10)
        var low = rangeLow
        var high = rangeHigh
        if (low == null || high == null || low >= totalKcal || high <= totalKcal) {
            low = roundTo10(totalKcal * 0.85)
            high = roundTo10(totalKcal * 1.15)
        }
        var lowValue = low ?: 0
        var highValue = high ?: totalKcal
        if (lowValue >= totalKcal) lowValue = (totalKcal - 1).coerceAtLeast(0)
        if (highValue <= totalKcal) highValue = totalKcal + 1

        val hits = (items.map { it.name } + dishName)
            .flatMap { text -> allergies.filter { text.contains(it, ignoreCase = true) } }
            .distinct()

        return VisionOutcome.Success(
            VisionAnalysis(
                dishName = dishName,
                items = items,
                totalKcal = totalKcal,
                proteinG = protein.round1(),
                fatG = fat.round1(),
                carbG = carb.round1(),
                rangeLow = lowValue,
                rangeHigh = highValue,
                confidence = confidence,
                uncertainties = notes.distinct(),
                questions = questions.distinct(),
                allergenHits = hits,
                needsReview = confidence < LOW_CONFIDENCE || questions.isNotEmpty() || abnormal,
            ),
        )
    }

    private fun parseItems(array: JSONArray?): List<VisionItem> {
        if (array == null) return emptyList()
        val result = mutableListOf<VisionItem>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            val kcal = item.number("kcal") ?: continue
            if (name.isBlank() || kcal < 0) continue
            result += VisionItem(
                name = name,
                grams = (item.number("grams") ?: 1.0).coerceIn(1.0, 2000.0),
                kcal = kcal.coerceIn(0.0, 2000.0),
                proteinG = (item.number("protein_g") ?: 0.0).coerceIn(0.0, 300.0),
                fatG = (item.number("fat_g") ?: 0.0).coerceIn(0.0, 300.0),
                carbG = (item.number("carb_g") ?: 0.0).coerceIn(0.0, 300.0),
                confidence = (item.number("confidence") ?: 0.5).coerceIn(0.0, 1.0),
            )
        }
        return result
    }

    private fun JSONObject.number(key: String, default: Double? = null): Double? {
        if (!has(key) || isNull(key)) return default
        val value = optDouble(key)
        return if (value.isNaN()) default else value
    }

    private fun JSONObject.strings(key: String): List<String> {
        val array = optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val text = array.optString(i).trim()
                if (text.isNotEmpty()) add(text)
            }
        }
    }

    private fun roundTo10(value: Double): Int = (value / 10.0).roundToInt() * 10

    private fun Double.round1(): Double = (this * 10).roundToInt() / 10.0
}
