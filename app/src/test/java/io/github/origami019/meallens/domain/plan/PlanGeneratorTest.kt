package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.ActivityLevel
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.AiRole
import io.github.origami019.meallens.data.local.AppMetaDao
import io.github.origami019.meallens.data.local.AppMetaEntity
import io.github.origami019.meallens.data.local.DailyTargetDao
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.DiningMode
import io.github.origami019.meallens.data.local.MealEntryDao
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.Pace
import io.github.origami019.meallens.data.local.PlanSource
import io.github.origami019.meallens.data.local.Sex
import io.github.origami019.meallens.data.local.UserProfileDao
import io.github.origami019.meallens.data.local.UserProfileEntity
import io.github.origami019.meallens.data.repository.AiSettingsRepository
import io.github.origami019.meallens.domain.ai.AiClient
import io.github.origami019.meallens.domain.ai.AiCompletion
import io.github.origami019.meallens.domain.ai.AiRequest
import io.github.origami019.meallens.domain.ai.AppError
import io.github.origami019.meallens.domain.secret.SecretStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanGeneratorTest {
    @Test
    fun generatesWithSelectedModelAndRequestMetadata() = runBlocking {
        val client = FakeAiClient(listOf(validPlan().toString()))
        val generator = generator(client)

        val result = generator.generate("2026-11-01")

        assertTrue(result is PlanGenerationResult.Success)
        val request = client.requests.single()
        assertEquals(AiProvider.QWEN, request.provider)
        assertEquals("qwen3.8-flash", request.modelId)
        assertEquals(AiRole.PLAN, request.role)
        assertEquals(PlanPrompt.VERSION, request.promptVersion)
        assertEquals(PlanPrompt.TEMPERATURE, request.temperature, 0.0)
        assertEquals("2026-11-01", request.planDate)
        assertTrue(request.messages.first().text!!.contains("只输出一个 JSON"))
    }

    @Test
    fun retriesOnceWithRepairPromptThenSucceeds() = runBlocking {
        val invalid = validPlan().apply {
            getJSONArray("meals").getJSONObject(1).getJSONArray("options")
                .getJSONObject(0).put("kcal", 1000)
        }
        val client = FakeAiClient(listOf(invalid.toString(), validPlan().toString()))
        val generator = generator(client)

        val result = generator.generate("2026-11-01")

        assertTrue(result is PlanGenerationResult.Success)
        assertEquals(2, client.requests.size)
        val repair = client.requests[1]
        assertEquals(4, repair.messages.size)
        assertEquals("assistant", repair.messages[2].role)
        assertTrue(repair.messages[3].text!!.contains("没有通过程序校验"))
    }

    @Test
    fun retriesInvalidResponseOnceThenSucceeds() = runBlocking {
        val client = FakeAiClient(
            responses = listOf(validPlan().toString()),
            failures = listOf(AppError.InvalidResponse("模型输出被截断")),
        )
        val generator = generator(client)

        val result = generator.generate("2026-11-01")

        assertTrue(result is PlanGenerationResult.Success)
        assertEquals(2, client.requests.size)
        assertEquals(4_000, client.requests[1].maxTokens)
    }

    @Test
    fun noKeyFallsBackOfflineWithoutCallingModel() = runBlocking {
        val client = FakeAiClient(listOf(validPlan().toString()))
        val generator = generator(client, storeKey = false)

        val result = generator.generate("2026-11-01")

        assertTrue(result is PlanGenerationResult.OfflineFallback)
        assertEquals(fallbackDay, (result as PlanGenerationResult.OfflineFallback).day)
        assertTrue(client.requests.isEmpty())
    }

    @Test
    fun missingProfileFailsBeforeCallingModel() = runBlocking {
        val client = FakeAiClient(listOf(validPlan().toString()))
        val generator = generator(client, includeProfile = false)

        val result = generator.generate("2026-11-01")

        assertTrue(result is PlanGenerationResult.Failure)
        assertTrue(client.requests.isEmpty())
    }

    private suspend fun generator(
        client: AiClient,
        includeProfile: Boolean = true,
        storeKey: Boolean = true,
    ): PlanGenerator {
        val meta = FakeMetaDao()
        val secret = FakeSecretStore().apply {
            if (storeKey) saveApiKey(AiProvider.QWEN, "sk-test")
        }
        val settings = AiSettingsRepository(meta, secret)
        settings.selectProvider(AiProvider.QWEN)
        if (storeKey) {
            settings.saveValidatedModel(AiProvider.QWEN, "qwen3.8-flash", null)
        }
        return PlanGenerator(
            aiClient = client,
            settingsRepository = settings,
            profileDao = FakeProfileDao(if (includeProfile) profile() else null),
            targetDao = FakeTargetDao(target()),
            mealEntryDao = FakeMealEntryDao(),
            starterPlanSource = { _, _, _ -> fallbackDay },
        )
    }

    private val fallbackDay = PlanDay(
        date = "2026-11-01",
        meals = emptyList(),
        dailyNote = "离线示例",
        source = PlanSource.OFFLINE,
        promptVersion = StarterPlanParser.VERSION,
    )

    private class FakeAiClient(
        responses: List<String>,
        failures: List<Throwable> = emptyList(),
    ) : AiClient {
        private val responses = responses.toMutableList()
        private val failures = failures.toMutableList()
        val requests = mutableListOf<AiRequest>()

        override suspend fun complete(request: AiRequest): AiCompletion {
            requests += request
            if (failures.isNotEmpty()) throw failures.removeAt(0)
            val content = if (responses.isEmpty()) "" else responses.removeAt(0)
            return AiCompletion(
                provider = request.provider,
                modelId = request.modelId,
                content = content,
                tokensIn = 10,
                tokensOut = 10,
                latencyMs = 1L,
                finishReason = "stop",
            )
        }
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

        override suspend fun hasApiKey(provider: AiProvider): Boolean =
            values[provider] != null
    }

    private class FakeProfileDao(private val profile: UserProfileEntity?) : UserProfileDao {
        override fun observe(): Flow<UserProfileEntity?> = flowOf(profile)

        override suspend fun get(): UserProfileEntity? = profile

        override suspend fun upsert(profile: UserProfileEntity) = Unit

        override suspend fun clearAll() = Unit
    }

    private class FakeTargetDao(private val target: DailyTargetEntity) : DailyTargetDao {
        override fun observe(date: String): Flow<DailyTargetEntity?> = flowOf(target)

        override suspend fun get(date: String): DailyTargetEntity? = target

        override suspend fun getRange(from: String, to: String): List<DailyTargetEntity> =
            listOf(target)

        override suspend fun getAll(): List<DailyTargetEntity> = listOf(target)

        override suspend fun upsert(target: DailyTargetEntity) = Unit

        override suspend fun clearAll() = Unit
    }

    private class FakeMealEntryDao : MealEntryDao {
        override fun observeByDate(date: String): Flow<List<MealEntryEntity>> = flowOf(emptyList())

        override fun observeDatesInRange(from: String, to: String): Flow<List<String>> = flowOf(emptyList())

        override fun observeRange(from: String, to: String): Flow<List<MealEntryEntity>> = flowOf(emptyList())

        override suspend fun get(id: String): MealEntryEntity? = null

        override suspend fun recent(limit: Int): List<MealEntryEntity> = emptyList()

        override suspend fun getAll(): List<MealEntryEntity> = emptyList()

        override suspend fun upsert(entry: MealEntryEntity) = Unit

        override suspend fun softDelete(id: String, at: Long) = Unit

        override suspend fun restore(id: String, at: Long) = Unit

        override suspend fun purgeDeletedBefore(before: Long) = Unit

        override suspend fun clearAll() = Unit
    }

    private fun validPlan(): JSONObject {
        val root = JSONObject()
        val meals = JSONArray()
        for ((type, kcal) in listOf("breakfast" to 600, "lunch" to 800, "dinner" to 600)) {
            val options = JSONArray()
            repeat(2) { i ->
                options.put(
                    JSONObject()
                        .put("title", "${type}方案${i + 1}")
                        .put("kcal", kcal)
                        .put("protein_g", 30)
                        .put("fat_g", 20)
                        .put("carb_g", 60)
                        .put("prep_min", 15)
                        .put(
                            "ingredients",
                            JSONArray().put(JSONObject().put("name", "食材$type$i").put("grams", 100)),
                        )
                        .put("steps", JSONArray().put("清洗食材").put("简单烹饪"))
                        .put("why", "高蛋白且饱腹感强"),
                )
            }
            meals.put(JSONObject().put("type", type).put("options", options))
        }
        return root.put("meals", meals).put("daily_note", "全天饮水 1.5–2L，按计划吃。")
    }

    private fun target() = DailyTargetEntity(
        date = "2026-11-01",
        bmr = 1500.0,
        tdee = 2000.0,
        deficitKcal = 500.0,
        kcalTarget = 2000,
        proteinG = 120,
        fatG = 60,
        carbG = 250,
        fiberG = 30,
        splitJson = "[30,40,30]",
        rateKgWeek = 0.4,
        formulaVersion = "1.0.0",
        source = "FORMULA",
        createdAt = 0L,
    )

    private fun profile() = UserProfileEntity(
        sex = Sex.FEMALE,
        birthYear = 1998,
        heightCm = 170.0,
        currentWeightKg = 70.0,
        targetWeightKg = 65.0,
        activityLevel = ActivityLevel.LIGHT,
        pace = Pace.STANDARD,
        allergiesJson = "[]",
        dislikesJson = "[]",
        maxPrepMin = 30,
        cookingSkill = "BEGINNER",
        mealSplitJson = "[30,40,30]",
        units = "METRIC",
        calorieAdjustmentKcal = 0,
        dayStartHour = 0,
        diningMode = DiningMode.OUTSIDE,
        createdAt = 0L,
        updatedAt = 0L,
    )
}
