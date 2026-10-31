package io.github.origami019.meallens.ui.feature.camera

import io.github.origami019.meallens.data.local.FoodItemEntity
import io.github.origami019.meallens.domain.ai.VisionAnalysis
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * An editable copy of a vision result. The original item values are kept as
 * references so changing grams can rescale energy and macros proportionally.
 */
data class VisionDraftItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val gramsText: String,
    val referenceGrams: Double,
    val referenceKcal: Double,
    val referenceProteinG: Double,
    val referenceFatG: Double,
    val referenceCarbG: Double,
    val confidence: Double,
) {
    val isWholeMeal: Boolean get() = referenceGrams <= 0.0

    val grams: Double
        get() = if (isWholeMeal) {
            0.0
        } else {
            gramsText.toDoubleOrNull()?.coerceIn(0.0, 2000.0) ?: 0.0
        }

    private val factor: Double
        get() = if (isWholeMeal) {
            1.0
        } else if (referenceGrams > 0.0) {
            grams / referenceGrams
        } else {
            0.0
        }

    val kcal: Double get() = referenceKcal * factor
    val proteinG: Double get() = referenceProteinG * factor
    val fatG: Double get() = referenceFatG * factor
    val carbG: Double get() = referenceCarbG * factor

    fun withName(value: String): VisionDraftItem = copy(name = value)

    fun withGramsText(value: String): VisionDraftItem = copy(gramsText = value)
}

data class VisionDraft(
    val dishName: String,
    val items: List<VisionDraftItem>,
    val confidence: Double,
    val rangeLow: Int,
    val rangeHigh: Int,
    val originalTotalKcal: Int,
    val uncertainties: List<String>,
    val questions: List<String>,
    val allergenHits: List<String>,
    val needsReview: Boolean,
) {
    val totalKcal: Int
        get() = items.sumOf { it.kcal.roundToInt() }.coerceAtLeast(0)

    val proteinG: Double get() = items.sumOf { it.proteinG }
    val fatG: Double get() = items.sumOf { it.fatG }
    val carbG: Double get() = items.sumOf { it.carbG }

    /**
     * Keep the original low/high interval proportional to the edited total,
     * while always leaving the edited total strictly between the bounds.
     */
    val editedRangeLow: Int
        get() {
            if (totalKcal <= 0) return 0
            val scaled = if (originalTotalKcal > 0) {
                (rangeLow.toDouble() * totalKcal / originalTotalKcal).roundToInt()
            } else {
                totalKcal
            }
            return min(scaled, totalKcal - 10).coerceAtLeast(0)
        }

    val editedRangeHigh: Int
        get() {
            if (totalKcal <= 0) return 10
            val scaled = if (originalTotalKcal > 0) {
                (rangeHigh.toDouble() * totalKcal / originalTotalKcal).roundToInt()
            } else {
                totalKcal
            }
            return max(scaled, totalKcal + 10)
        }

    val needsReviewNow: Boolean
        get() = needsReview || totalKcal < 20 || totalKcal > 3000

    fun withDishName(value: String): VisionDraft = copy(dishName = value)

    fun withItemName(id: String, value: String): VisionDraft = copy(
        items = items.map { if (it.id == id) it.withName(value) else it },
    )

    fun withItemGrams(id: String, value: String): VisionDraft = copy(
        items = items.map { if (it.id == id) it.withGramsText(value) else it },
    )

    fun withoutItem(id: String): VisionDraft = copy(items = items.filterNot { it.id == id })

    fun validationError(): String? {
        if (dishName.trim().isEmpty()) return "请填写菜名"
        if (items.isEmpty()) return "至少保留一个分项"
        for (item in items) {
            if (item.name.trim().isEmpty()) return "分项名称不能为空"
            if (!item.isWholeMeal && item.grams <= 0.0) return "克数需大于 0"
        }
        if (totalKcal <= 0) return "总热量需大于 0"
        return null
    }

    fun toFoodItems(entryId: String): List<FoodItemEntity> = items.mapIndexed { index, item ->
        FoodItemEntity(
            entryId = entryId,
            name = item.name.trim(),
            grams = item.grams,
            kcal = item.kcal,
            proteinG = item.proteinG,
            fatG = item.fatG,
            carbG = item.carbG,
            confidence = item.confidence,
            source = "AI",
            sortOrder = index,
        )
    }

    companion object {
        fun from(analysis: VisionAnalysis): VisionDraft = VisionDraft(
            dishName = analysis.dishName,
            items = analysis.items.map { item ->
                val referenceGrams = if (item.grams > 0.0) item.grams else 0.0
                VisionDraftItem(
                    name = item.name,
                    gramsText = if (referenceGrams > 0.0) formatGrams(item.grams) else "",
                    referenceGrams = referenceGrams,
                    referenceKcal = item.kcal,
                    referenceProteinG = item.proteinG,
                    referenceFatG = item.fatG,
                    referenceCarbG = item.carbG,
                    confidence = item.confidence,
                )
            },
            confidence = analysis.confidence,
            rangeLow = analysis.rangeLow,
            rangeHigh = analysis.rangeHigh,
            originalTotalKcal = analysis.totalKcal,
            uncertainties = analysis.uncertainties,
            questions = analysis.questions,
            allergenHits = analysis.allergenHits,
            needsReview = analysis.needsReview,
        )

        private fun formatGrams(value: Double): String =
            String.format(Locale.US, "%.1f", value).removeSuffix(".0")
    }
}
