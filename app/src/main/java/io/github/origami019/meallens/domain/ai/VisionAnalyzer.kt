package io.github.origami019.meallens.domain.ai

import io.github.origami019.meallens.data.local.AiRole
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.UserProfileDao
import io.github.origami019.meallens.data.repository.AiSettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray

@Singleton
class VisionAnalyzer @Inject constructor(
    private val settingsRepository: AiSettingsRepository,
    private val userProfileDao: UserProfileDao,
    private val client: AiClient,
) {
    suspend fun analyze(imageDataUrl: String, mealType: MealType): VisionOutcome {
        val snapshot = settingsRepository.load()
        val provider = snapshot.selectedProvider
        val status = snapshot.providers.first { it.catalog.provider == provider }
        val apiKey = settingsRepository.getApiKey(provider)
            ?: throw AppError.MissingApiKey(provider)

        val allergies = userProfileDao.get()
            ?.allergiesJson
            ?.toAllergies()
            .orEmpty()

        val completion = client.complete(
            AiRequest(
                provider = provider,
                modelId = status.modelId,
                apiKey = apiKey,
                role = AiRole.VISION,
                promptVersion = VisionPrompt.VERSION,
                messages = listOf(
                    AiMessage.system(VisionPrompt.SYSTEM),
                    AiMessage.userWithImage(
                        text = VisionPrompt.userPrompt(mealType),
                        imageDataUrl = imageDataUrl,
                    ),
                ),
                maxTokens = VisionPrompt.MAX_TOKENS,
                temperature = VisionPrompt.TEMPERATURE,
            ),
        )

        return VisionParser.parse(completion.content, allergies)
    }

    private fun String.toAllergies(): Set<String> = try {
        val array = JSONArray(this)
        buildSet {
            for (i in 0 until array.length()) {
                val value = array.optString(i).trim()
                if (value.isNotEmpty()) add(value)
            }
        }
    } catch (_: Exception) {
        emptySet()
    }
}
