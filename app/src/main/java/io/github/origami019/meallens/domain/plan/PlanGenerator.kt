package io.github.origami019.meallens.domain.plan

import io.github.origami019.meallens.data.local.AiRole
import io.github.origami019.meallens.data.local.DailyTargetDao
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.MealEntryDao
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.UserProfileDao
import io.github.origami019.meallens.data.local.UserProfileEntity
import io.github.origami019.meallens.data.repository.AiSettingsRepository
import io.github.origami019.meallens.domain.ai.AiClient
import io.github.origami019.meallens.domain.ai.AiMessage
import io.github.origami019.meallens.domain.ai.AiRequest
import io.github.origami019.meallens.domain.ai.AppError
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlanGenerator @Inject constructor(
    private val aiClient: AiClient,
    private val settingsRepository: AiSettingsRepository,
    private val profileDao: UserProfileDao,
    private val targetDao: DailyTargetDao,
    private val mealEntryDao: MealEntryDao,
    private val starterPlanSource: StarterPlanSource,
) {
    suspend fun isAiConfigured(): Boolean {
        val snapshot = settingsRepository.load()
        val provider = snapshot.selectedProvider
        val providerStatus = snapshot.providers.firstOrNull {
            it.catalog.provider == provider
        } ?: return false
        return !settingsRepository.getApiKey(provider).isNullOrBlank() &&
            providerStatus.modelId.isNotBlank()
    }

    suspend fun generate(
        date: String,
        avoidDishes: List<String> = emptyList(),
    ): PlanGenerationResult {
        val profile = profileDao.get()
            ?: return PlanGenerationResult.Failure(AppError.Storage("请先完成减脂档案"))
        val target = targetDao.get(date)
            ?: return PlanGenerationResult.Failure(AppError.Storage("请先生成今天的减脂目标"))
        val snapshot = settingsRepository.load()
        val provider = snapshot.selectedProvider
        val providerStatus = snapshot.providers.firstOrNull { it.catalog.provider == provider }
            ?: return offline(date, target, profile)
        val apiKey = settingsRepository.getApiKey(provider)
            ?: return offline(date, target, profile)
        val recentDishes = mealEntryDao.recent(20)
            .mapNotNull { it.title?.trim()?.takeIf(String::isNotEmpty) }
            .distinct()
            .take(20)

        val messages = mutableListOf(
            AiMessage.system(PlanPrompt.SYSTEM_PROMPT),
            AiMessage.user(
                PlanPrompt.userPrompt(
                    date = date,
                    target = target,
                    profile = profile,
                    recentDishes = recentDishes,
                    avoidDishes = avoidDishes,
                ),
            ),
        )
        val request = AiRequest(
            provider = provider,
            modelId = providerStatus.modelId,
            apiKey = apiKey,
            role = AiRole.PLAN,
            promptVersion = PlanPrompt.VERSION,
            messages = messages,
            maxTokens = providerStatus.catalog.planMaxTokens,
            temperature = PlanPrompt.TEMPERATURE,
            planDate = date,
        )

        var first = runAttempt(request, target, profile, recentDishes)
        if (first is Attempt.Error) {
            if (first.error is AppError.InvalidResponse) {
                first = runAttempt(
                    request.copy(maxTokens = maxOf(request.maxTokens, 4_000)),
                    target,
                    profile,
                    recentDishes,
                )
            }
            if (first is Attempt.Error) {
                return first.toResult { offline(date, target, profile) }
            }
        }
        val firstOk = first as Attempt.Ok
        if (firstOk.parsed is PlanParseResult.Success &&
            firstOk.parsed.day.meals.all { it.options.size == 2 }
        ) {
            return PlanGenerationResult.Success(firstOk.parsed.day.withMetadata(providerStatus.modelId))
        }

        val issues = when (val parsed = firstOk.parsed) {
            is PlanParseResult.Invalid -> parsed.issues
            is PlanParseResult.Success -> listOf(
                PlanIssue(
                    PlanIssueCode.OPTIONS_COUNT,
                    "每餐需要 2 个方案，上一版因过敏原或重复被过滤后不足 2 个",
                ),
            )
        }
        val repairRequest = request.copy(
            messages = messages + listOf(
                AiMessage(role = "assistant", text = firstOk.raw),
                AiMessage.user(PlanPrompt.repairPrompt(issues)),
            ),
        )
        val second = runAttempt(repairRequest, target, profile, recentDishes)
        if (second is Attempt.Error) {
            return second.toResult { offline(date, target, profile) }
        }
        val secondOk = second as Attempt.Ok
        return when (val parsed = secondOk.parsed) {
            is PlanParseResult.Success -> {
                if (parsed.day.meals.all { it.options.size == 2 }) {
                    PlanGenerationResult.Success(parsed.day.withMetadata(providerStatus.modelId))
                } else {
                    offline(date, target, profile)
                }
            }
            is PlanParseResult.Invalid -> offline(date, target, profile)
        }
    }

    suspend fun generateMeal(
        date: String,
        mealType: MealType,
        avoidDishes: List<String>,
    ): PlanGenerationResult {
        val profile = profileDao.get()
            ?: return PlanGenerationResult.Failure(AppError.Storage("请先完成减脂档案"))
        val target = targetDao.get(date)
            ?: return PlanGenerationResult.Failure(AppError.Storage("请先生成今天的减脂目标"))
        val snapshot = settingsRepository.load()
        val provider = snapshot.selectedProvider
        val providerStatus = snapshot.providers.firstOrNull {
            it.catalog.provider == provider
        } ?: return PlanGenerationResult.Failure(AppError.MissingApiKey(provider))
        val apiKey = settingsRepository.getApiKey(provider)
            ?: return PlanGenerationResult.Failure(AppError.MissingApiKey(provider))
        val messages = listOf(
            AiMessage.system(PlanPrompt.MEAL_SYSTEM_PROMPT),
            AiMessage.user(
                PlanPrompt.mealUserPrompt(
                    date = date,
                    target = target,
                    profile = profile,
                    mealType = mealType,
                    avoidDishes = avoidDishes,
                ),
            ),
        )
        val request = AiRequest(
            provider = provider,
            modelId = providerStatus.modelId,
            apiKey = apiKey,
            role = AiRole.PLAN,
            promptVersion = PlanPrompt.MEAL_VERSION,
            messages = messages,
            maxTokens = minOf(providerStatus.catalog.planMaxTokens, 2_400).coerceAtLeast(1_200),
            temperature = PlanPrompt.MEAL_TEMPERATURE,
            planDate = date,
        )
        return try {
            val completion = aiClient.complete(request)
            when (val parsed = PlanParser.parseMeal(
                raw = completion.content,
                target = target,
                profile = profile,
                mealType = mealType,
                avoidDishes = avoidDishes,
            )) {
                is PlanParseResult.Success -> PlanGenerationResult.Success(
                    parsed.day.copy(
                        source = io.github.origami019.meallens.data.local.PlanSource.AI,
                        model = providerStatus.modelId,
                        promptVersion = PlanPrompt.MEAL_VERSION,
                    ),
                )
                is PlanParseResult.Invalid -> {
                    val repair = aiClient.complete(
                        request.copy(
                            messages = messages + listOf(
                                AiMessage(role = "assistant", text = completion.content),
                                AiMessage.user(PlanPrompt.repairPrompt(parsed.issues)),
                            ),
                        ),
                    )
                    when (val retried = PlanParser.parseMeal(
                        raw = repair.content,
                        target = target,
                        profile = profile,
                        mealType = mealType,
                        avoidDishes = avoidDishes,
                    )) {
                        is PlanParseResult.Success -> PlanGenerationResult.Success(
                            retried.day.copy(
                                source = io.github.origami019.meallens.data.local.PlanSource.AI,
                                model = providerStatus.modelId,
                                promptVersion = PlanPrompt.MEAL_VERSION,
                            ),
                        )
                        is PlanParseResult.Invalid -> PlanGenerationResult.Failure(
                            AppError.InvalidResponse(
                                retried.issues.firstOrNull()?.message ?: "AI 没有给出可用的新方案",
                            ),
                        )
                    }
                }
            }
        } catch (e: AppError) {
            PlanGenerationResult.Failure(e)
        } catch (e: Exception) {
            PlanGenerationResult.Failure(AppError.Unknown)
        }
    }

    private fun offline(
        date: String,
        target: DailyTargetEntity,
        profile: UserProfileEntity,
    ): PlanGenerationResult.OfflineFallback = PlanGenerationResult.OfflineFallback(
        day = starterPlanSource.forDate(date, target, profile),
    )

    private suspend fun runAttempt(
        request: AiRequest,
        target: DailyTargetEntity,
        profile: UserProfileEntity,
        recentDishes: List<String>,
    ): Attempt {
        return try {
            val completion = aiClient.complete(request)
            val parsed = PlanParser.parse(
                raw = completion.content,
                target = target,
                profile = profile,
                recentDishes = recentDishes,
            )
            Attempt.Ok(completion.content, parsed)
        } catch (e: AppError) {
            Attempt.Error(e)
        }
    }

    private fun PlanDay.withMetadata(modelId: String): PlanDay = copy(
        source = io.github.origami019.meallens.data.local.PlanSource.AI,
        model = modelId,
        promptVersion = PlanPrompt.VERSION,
    )

    private sealed interface Attempt {
        data class Ok(
            val raw: String,
            val parsed: PlanParseResult,
        ) : Attempt

        data class Error(val error: AppError) : Attempt {
            fun toResult(offline: () -> PlanGenerationResult): PlanGenerationResult = when (error) {
                AppError.NoNetwork,
                AppError.Timeout,
                is AppError.MissingApiKey -> offline()
                else -> PlanGenerationResult.Failure(error)
            }
        }
    }
}
