package io.github.origami019.meallens.domain.ai

import io.github.origami019.meallens.data.local.ActivityLevel
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AppMetaDao
import io.github.origami019.meallens.data.local.AppMetaEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.Pace
import io.github.origami019.meallens.data.local.Sex
import io.github.origami019.meallens.data.local.UserProfileDao
import io.github.origami019.meallens.data.local.UserProfileEntity
import io.github.origami019.meallens.data.repository.AiSettingsRepository
import io.github.origami019.meallens.domain.secret.SecretStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionAnalyzerTest {
    @Test
    fun missingKeyThrowsMissingApiKey() = runBlocking {
        val analyzer = analyzer(secretStore = FakeSecretStore())
        try {
            analyzer.analyze("data:image/jpeg;base64,AA==", MealType.LUNCH)
            throw AssertionError("expected MissingApiKey")
        } catch (error: AppError.MissingApiKey) {
            assertEquals(AiProvider.QWEN, error.provider)
        }
    }

    @Test
    fun buildsVisionRequestWithSelectedModelAndImage() = runBlocking {
        val client = FakeClient(
            """{"is_food":true,"dish_name":"鸡腿土豆","items":[{"name":"鸡腿","grams":150,"kcal":300},{"name":"土豆","grams":100,"kcal":120}],"confidence":0.8}""",
        )
        val analyzer = analyzer(
            secretStore = FakeSecretStore().apply { saveApiKey(AiProvider.QWEN, "sk-secret") },
            client = client,
            profile = profile(),
        )

        val result = analyzer.analyze("data:image/jpeg;base64,AA==", MealType.DINNER)

        assertTrue(result is VisionOutcome.Success)
        val request = client.request!!
        assertEquals(AiProvider.QWEN, request.provider)
        assertEquals("qwen3-omni-flash", request.modelId)
        assertEquals("sk-secret", request.apiKey)
        assertEquals(VisionPrompt.VERSION, request.promptVersion)
        assertEquals(VisionPrompt.MAX_TOKENS, request.maxTokens)
        assertEquals(2, request.messages.size)
        assertEquals("system", request.messages[0].role)
        assertEquals("user", request.messages[1].role)
        assertTrue(request.messages[1].imageDataUrl!!.startsWith("data:image/jpeg;base64,"))
        assertEquals("餐次：DINNER。请分析这张照片。", request.messages[1].text)
        assertEquals(420, (result as VisionOutcome.Success).analysis.totalKcal)
    }

    @Test
    fun notFoodResponseReturnsNotFood() = runBlocking {
        val analyzer = analyzer(
            secretStore = FakeSecretStore().apply { saveApiKey(AiProvider.QWEN, "sk-secret") },
            client = FakeClient("""{"is_food":false,"items":[]}"""),
        )
        assertEquals(VisionOutcome.NotFood, analyzer.analyze("data:image/jpeg;base64,AA==", MealType.SNACK))
    }

    private fun analyzer(
        secretStore: FakeSecretStore,
        client: FakeClient = FakeClient("""{"is_food":false}"""),
        profile: UserProfileEntity? = profile(),
    ): VisionAnalyzer {
        val meta = FakeMetaDao()
        val settings = AiSettingsRepository(meta, secretStore)
        return VisionAnalyzer(settings, FakeUserProfileDao(profile), client)
    }

    private fun profile() = UserProfileEntity(
        sex = Sex.FEMALE,
        birthYear = 1998,
        heightCm = 165.0,
        currentWeightKg = 60.0,
        targetWeightKg = 55.0,
        activityLevel = ActivityLevel.LIGHT,
        pace = Pace.STANDARD,
        allergiesJson = "[\"花生\"]",
        createdAt = 0,
        updatedAt = 0,
    )

    private class FakeClient(
        private val content: String,
    ) : AiClient {
        var request: AiRequest? = null

        override suspend fun complete(request: AiRequest): AiCompletion {
            this.request = request
            return AiCompletion(
                provider = request.provider,
                modelId = request.modelId,
                content = content,
                tokensIn = 1,
                tokensOut = 1,
                latencyMs = 1,
                finishReason = "stop",
            )
        }
    }

    private class FakeUserProfileDao(
        private val profile: UserProfileEntity?,
    ) : UserProfileDao {
        override fun observe(): Flow<UserProfileEntity?> = flowOf(profile)

        override suspend fun get(): UserProfileEntity? = profile

        override suspend fun upsert(profile: UserProfileEntity) = Unit

        override suspend fun clearAll() = Unit
    }

    private class FakeMetaDao : AppMetaDao {
        private val values = mutableMapOf<String, String>()

        override suspend fun get(key: String): String? = values[key]

        override suspend fun upsert(entity: AppMetaEntity) {
            values[entity.key] = entity.value
        }
    }

    private class FakeSecretStore : SecretStore {
        private val values = mutableMapOf<AiProvider, String>()

        override suspend fun getApiKey(provider: AiProvider): String? = values[provider]

        override suspend fun saveApiKey(provider: AiProvider, apiKey: String) {
            values[provider] = apiKey
        }

        override suspend fun clearApiKey(provider: AiProvider) {
            values.remove(provider)
        }

        override suspend fun hasApiKey(provider: AiProvider): Boolean = values[provider] != null
    }
}
