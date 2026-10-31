package io.github.origami019.meallens.domain.ai

data class VisionItem(
    val name: String,
    val grams: Double,
    val kcal: Double,
    val proteinG: Double,
    val fatG: Double,
    val carbG: Double,
    val confidence: Double,
)

data class VisionAnalysis(
    val dishName: String,
    val items: List<VisionItem>,
    val totalKcal: Int,
    val proteinG: Double,
    val fatG: Double,
    val carbG: Double,
    val rangeLow: Int,
    val rangeHigh: Int,
    val confidence: Double,
    val uncertainties: List<String>,
    val questions: List<String>,
    val allergenHits: List<String>,
    val needsReview: Boolean,
)

sealed interface VisionOutcome {
    data class Success(val analysis: VisionAnalysis) : VisionOutcome

    data object NotFood : VisionOutcome
}
