package io.github.origami019.meallens.data.repository

import androidx.room.withTransaction
import io.github.origami019.meallens.data.local.DailyTargetDao
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.EntrySource
import io.github.origami019.meallens.data.local.EntryStatus
import io.github.origami019.meallens.data.local.FoodItemDao
import io.github.origami019.meallens.data.local.FoodItemEntity
import io.github.origami019.meallens.data.local.MealEntryDao
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealLensDatabase
import io.github.origami019.meallens.data.local.MealPlanDao
import io.github.origami019.meallens.data.local.MealPlanEntity
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.data.local.PlanSource
import io.github.origami019.meallens.domain.plan.PlanGenerationResult
import io.github.origami019.meallens.domain.plan.PlanGenerator
import io.github.origami019.meallens.domain.plan.PlanWarning
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

sealed interface PlanLoadResult {
    data class Success(
        val plans: List<MealPlanEntity>,
        val target: DailyTargetEntity?,
        val source: PlanSource,
        val warnings: List<PlanWarning>,
    ) : PlanLoadResult

    data class Failure(val message: String) : PlanLoadResult
}

sealed interface PlanAdoptResult {
    data class Adopted(
        val entryId: String,
        val replacedPlanId: Long? = null,
        val replacedEntryId: String? = null,
    ) : PlanAdoptResult
    data object AlreadyAdopted : PlanAdoptResult
    data class Failure(val message: String) : PlanAdoptResult
}

/** Keeps every option of a meal that has an adopted plan; replaces the rest. */
internal fun mergeGeneratedPlans(
    existing: List<MealPlanEntity>,
    generated: List<MealPlanEntity>,
): List<MealPlanEntity> {
    val adoptedMeals = existing
        .filter { it.adoptedEntryId != null }
        .map { it.mealType }
        .toSet()
    return existing.filter { it.mealType in adoptedMeals } +
        generated.filter { it.mealType !in adoptedMeals }
}

@Singleton
class PlanRepository @Inject constructor(
    private val mealPlanDao: MealPlanDao,
    private val targetDao: DailyTargetDao,
    private val profileRepository: ProfileRepository,
    private val generator: PlanGenerator,
    private val mealEntryDao: MealEntryDao,
    private val foodItemDao: FoodItemDao,
    private val database: MealLensDatabase,
) {
    fun observePlans(date: String): Flow<List<MealPlanEntity>> = mealPlanDao.observeByDate(date)

    fun observeTarget(date: String): Flow<DailyTargetEntity?> = targetDao.observe(date)

    /**
     * Loads an already generated plan, or generates one. Force replaces the
     * existing plan for the day; normal loads keep the user's current plan.
     */
    suspend fun loadOrGenerate(date: String, force: Boolean = false): PlanLoadResult {
        if (targetDao.get(date) == null && !profileRepository.ensureTodayTarget(date)) {
            return PlanLoadResult.Failure("请先完成减脂档案，三餐页才能按你的目标生成。")
        }
        val target = targetDao.get(date)
        val existing = mealPlanDao.getByDate(date)
        val cachedOffline = existing.isNotEmpty() &&
            existing.all { it.source == PlanSource.OFFLINE }
        val shouldGenerate = force || (cachedOffline && generator.isAiConfigured())
        if (existing.isNotEmpty() && !shouldGenerate) {
            return PlanLoadResult.Success(
                plans = existing,
                target = target,
                source = existing.first().source,
                warnings = emptyList(),
            )
        }

        val adoptedMeals = existing
            .filter { it.adoptedEntryId != null }
            .map { it.mealType }
            .toSet()
        if (force && adoptedMeals.size == MealType.entries.size) {
            return PlanLoadResult.Success(
                plans = existing,
                target = target,
                source = existing.first().source,
                warnings = emptyList(),
            )
        }

        return when (val result = generator.generate(date)) {
            is PlanGenerationResult.Success -> saveAndReturn(
                date = date,
                target = target,
                entities = result.day.toEntities(),
                preservedPlans = existing.filter { it.mealType in adoptedMeals },
            )
            is PlanGenerationResult.OfflineFallback -> {
                if (existing.isNotEmpty() && !force) {
                    return PlanLoadResult.Success(
                        plans = existing,
                        target = target,
                        source = existing.first().source,
                        warnings = emptyList(),
                    )
                }
                val day = result.day
                    ?: return PlanLoadResult.Failure("暂时无法生成餐单，请稍后重试。")
                saveAndReturn(
                    date = date,
                    target = target,
                    entities = day.toEntities(),
                    warnings = day.warnings,
                    preservedPlans = existing.filter { it.mealType in adoptedMeals },
                )
            }
            is PlanGenerationResult.Failure -> {
                if (existing.isNotEmpty() && !force) {
                    return PlanLoadResult.Success(
                        plans = existing,
                        target = target,
                        source = existing.first().source,
                        warnings = emptyList(),
                    )
                }
                PlanLoadResult.Failure(
                    result.error.message ?: "生成餐单失败，请稍后再试。",
                )
            }
        }
    }

    /**
     * Asks AI for fresh options for one meal and appends them instead of
     * replacing the other meals or the current option history.
     */
    suspend fun regenerateMeal(date: String, mealType: MealType): PlanLoadResult {
        val target = targetDao.get(date)
            ?: return PlanLoadResult.Failure("请先生成今天的减脂目标。")
        if (!generator.isAiConfigured()) {
            return PlanLoadResult.Failure("还没有配置 AI Key，请先到「我的 → AI 模型」填写。")
        }
        val existing = mealPlanDao.getByDate(date)
        if (existing.any { it.mealType == mealType && it.adoptedEntryId != null }) {
            return PlanLoadResult.Failure("这餐已经记录，先撤销再让 AI 换。")
        }
        val existingTitles = existing
            .filter { it.mealType == mealType }
            .mapNotNull { it.title.trim().takeIf(String::isNotEmpty) }
            .distinct()
        val result = generator.generateMeal(date, mealType, existingTitles)
        return when (result) {
            is PlanGenerationResult.Success -> {
                val start = (existing
                    .filter { it.mealType == mealType }
                    .maxOfOrNull { it.optionIndex } ?: -1) + 1
                val generated = result.day.toEntities()
                    .filter { it.mealType == mealType }
                    .filter { it.title !in existingTitles }
                    .distinctBy { it.title }
                    .mapIndexed { index, entity ->
                        entity.copy(
                            id = 0,
                            optionIndex = start + index,
                            adoptedEntryId = null,
                        )
                    }
                if (generated.isEmpty()) {
                    return PlanLoadResult.Failure("AI 没有给出新的菜名，请再试一次。")
                }
                database.withTransaction {
                    mealPlanDao.insertAll(generated)
                }
                val saved = mealPlanDao.getByDate(date)
                PlanLoadResult.Success(
                    plans = saved,
                    target = target,
                    source = PlanSource.AI,
                    warnings = result.day.warnings,
                )
            }
            is PlanGenerationResult.OfflineFallback ->
                PlanLoadResult.Failure("AI 暂时不可用，仍保留原来的餐单。")
            is PlanGenerationResult.Failure ->
                PlanLoadResult.Failure(result.error.message ?: "换一换失败，请稍后重试。")
        }
    }

    private suspend fun saveAndReturn(
        date: String,
        target: DailyTargetEntity?,
        entities: List<MealPlanEntity>,
        warnings: List<PlanWarning> = emptyList(),
        preservedPlans: List<MealPlanEntity> = emptyList(),
    ): PlanLoadResult.Success {
        val merged = mergeGeneratedPlans(preservedPlans, entities)
        database.withTransaction {
            mealPlanDao.deleteByDate(date)
            mealPlanDao.insertAll(merged)
        }
        val saved = mealPlanDao.getByDate(date)
        return PlanLoadResult.Success(
            plans = saved,
            target = target,
            source = saved.firstOrNull()?.source ?: PlanSource.OFFLINE,
            warnings = warnings,
        )
    }

    suspend fun clearAdopted(plan: MealPlanEntity) {
        mealPlanDao.clearAdopted(plan.id)
    }

    suspend fun adopt(plan: MealPlanEntity): PlanAdoptResult {
        val current = mealPlanDao.getByDate(plan.date).firstOrNull { it.id == plan.id }
            ?: return PlanAdoptResult.Failure("这份方案已失效，请重新生成。")
        if (current.adoptedEntryId != null) {
            return PlanAdoptResult.AlreadyAdopted
        }
        val replacedPlan = mealPlanDao.getByDate(current.date)
            .firstOrNull { it.mealType == current.mealType && it.adoptedEntryId != null }
        val replacedEntryId = replacedPlan?.adoptedEntryId
        val replacedPlanId = replacedPlan?.id
        val now = System.currentTimeMillis()
        val entryId = UUID.randomUUID().toString()
        val entry = MealEntryEntity(
            id = entryId,
            eatenAt = now,
            localDate = current.date,
            mealType = current.mealType,
            source = EntrySource.PLAN,
            status = EntryStatus.CONFIRMED,
            title = current.title,
            kcal = current.kcal,
            kcalLow = current.kcal,
            kcalHigh = current.kcal,
            proteinG = current.proteinG,
            fatG = current.fatG,
            carbG = current.carbG,
            confidence = 1.0,
            planId = current.id,
            note = current.why,
            createdAt = now,
            updatedAt = now,
        )
        val items = buildFoodItems(current, entryId)
        return runCatching {
            database.withTransaction {
                replacedEntryId?.let { oldEntryId ->
                    mealEntryDao.softDelete(oldEntryId, now)
                }
                mealPlanDao.clearAdoptedForMeal(current.date, current.mealType)
                mealEntryDao.upsert(entry)
                foodItemDao.deleteByEntry(entryId)
                foodItemDao.insertAll(items)
                mealPlanDao.markAdopted(current.id, entryId)
            }
            PlanAdoptResult.Adopted(
                entryId = entryId,
                replacedPlanId = replacedPlanId,
                replacedEntryId = replacedEntryId,
            )
        }.getOrElse {
            PlanAdoptResult.Failure("保存失败，请重试。")
        }
    }

    suspend fun undoAdopt(
        planId: Long,
        entryId: String,
        restorePlanId: Long? = null,
        restoreEntryId: String? = null,
    ) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            mealEntryDao.softDelete(entryId, now)
            mealPlanDao.clearAdopted(planId)
            if (restorePlanId != null && restoreEntryId != null) {
                mealEntryDao.restore(restoreEntryId, now)
                mealPlanDao.markAdopted(restorePlanId, restoreEntryId)
            }
        }
    }

    private fun buildFoodItems(plan: MealPlanEntity, entryId: String): List<FoodItemEntity> {
        val ingredients = runCatching {
            val array = JSONArray(plan.ingredientsJson)
            List(array.length()) { index ->
                val item = array.optJSONObject(index) ?: return@List null
                val name = item.optString("name").trim()
                val grams = item.optDouble("grams", 0.0)
                if (name.isEmpty() || grams <= 0.0) null else name to grams
            }.filterNotNull()
        }.getOrElse { emptyList() }

        if (ingredients.isEmpty()) {
            return listOf(
                FoodItemEntity(
                    entryId = entryId,
                    name = plan.title,
                    grams = 0.0,
                    kcal = plan.kcal.toDouble(),
                    proteinG = plan.proteinG,
                    fatG = plan.fatG,
                    carbG = plan.carbG,
                    confidence = 1.0,
                    source = "PLAN",
                    sortOrder = 0,
                ),
            )
        }

        val totalGrams = ingredients.sumOf { it.second }.coerceAtLeast(1.0)
        var remainingKcal = plan.kcal
        var remainingProtein = plan.proteinG
        var remainingFat = plan.fatG
        var remainingCarb = plan.carbG
        return ingredients.mapIndexed { index, (name, grams) ->
            val isLast = index == ingredients.lastIndex
            val ratio = grams / totalGrams
            val kcal = if (isLast) remainingKcal else (plan.kcal * ratio).roundToInt()
            val protein = if (isLast) remainingProtein else plan.proteinG * ratio
            val fat = if (isLast) remainingFat else plan.fatG * ratio
            val carb = if (isLast) remainingCarb else plan.carbG * ratio
            remainingKcal -= kcal
            remainingProtein -= protein
            remainingFat -= fat
            remainingCarb -= carb
            FoodItemEntity(
                entryId = entryId,
                name = name,
                grams = grams,
                kcal = kcal.toDouble(),
                proteinG = protein,
                fatG = fat,
                carbG = carb,
                confidence = 1.0,
                source = "PLAN",
                sortOrder = index,
            )
        }
    }
}
