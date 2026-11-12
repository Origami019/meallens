package io.github.origami019.meallens.data.backup

import io.github.origami019.meallens.data.local.BodyMeasurementEntity
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.FoodItemEntity
import io.github.origami019.meallens.data.local.MealEntryEntity
import io.github.origami019.meallens.data.local.MealPlanEntity
import io.github.origami019.meallens.data.local.WeightLogEntity

data class BackupMergeResult(
    val tables: BackupTables,
    val remotePreferredEntryIds: Set<String>,
)

/**
 * Conservative local-first merge for a single-user sync folder.
 *
 * Local rows always survive. Remote rows are only added when a local row with
 * the same natural key does not exist. Meal entries are the exception: both
 * copies have stable UUIDs, so the newer updatedAt wins (including tombstones).
 * Nothing is deleted because the other side is missing a row.
 */
object BackupTablesMerger {
    fun merge(local: BackupTables, remote: BackupTables): BackupMergeResult {
        val weightByDate = linkedMapOf<String, WeightLogEntity>()
        local.weightLogs.forEach { weightByDate[it.date] = it }
        remote.weightLogs.forEach { remoteWeight ->
            weightByDate.putIfAbsent(remoteWeight.date, remoteWeight.copy(id = 0))
        }

        val targetByDate = linkedMapOf<String, DailyTargetEntity>()
        local.dailyTargets.forEach { targetByDate[it.date] = it }
        remote.dailyTargets.forEach { remoteTarget ->
            targetByDate.putIfAbsent(remoteTarget.date, remoteTarget)
        }

        val localEntries = local.mealEntries.associateBy { it.id }
        val remoteEntries = remote.mealEntries.associateBy { it.id }
        val entryIds = localEntries.keys + remoteEntries.keys
        val chosenEntries = linkedMapOf<String, MealEntryEntity>()
        val remotePreferred = linkedSetOf<String>()
        entryIds.forEach { id ->
            val localEntry = localEntries[id]
            val remoteEntry = remoteEntries[id]
            when {
                localEntry == null && remoteEntry != null -> {
                    chosenEntries[id] = remoteEntry.copy()
                    remotePreferred += id
                }
                localEntry != null && remoteEntry == null -> chosenEntries[id] = localEntry
                localEntry != null && remoteEntry != null -> {
                    if (remoteEntry.updatedAt > localEntry.updatedAt) {
                        chosenEntries[id] = remoteEntry
                        remotePreferred += id
                    } else {
                        chosenEntries[id] = localEntry
                    }
                }
            }
        }

        val localItems = local.foodItems.groupBy { it.entryId }
        val remoteItems = remote.foodItems.groupBy { it.entryId }
        val foodItems = chosenEntries.keys.flatMap { id ->
            val source = if (id in remotePreferred) remoteItems[id] else localItems[id]
            source.orEmpty().mapIndexed { index, item ->
                item.copy(id = 0, entryId = id, sortOrder = index)
            }
        }

        val planMap = linkedMapOf<String, MealPlanEntity>()
        local.mealPlans.forEach { plan ->
            planMap["${plan.date}|${plan.mealType}|${plan.optionIndex}"] = plan
        }
        remote.mealPlans.forEach { plan ->
            planMap.putIfAbsent(
                "${plan.date}|${plan.mealType}|${plan.optionIndex}",
                plan.copy(id = 0),
            )
        }

        val dishMap = linkedMapOf<String, io.github.origami019.meallens.data.local.DishCacheEntity>()
        local.dishCache.forEach { dish -> dishMap[dish.normalizedName] = dish }
        remote.dishCache.forEach { dish ->
            dishMap.putIfAbsent(dish.normalizedName, dish.copy(id = 0))
        }

        val bodyMap = linkedMapOf<String, BodyMeasurementEntity>()
        local.bodyMeasurements.forEach { body -> bodyMap[body.date] = body }
        remote.bodyMeasurements.forEach { body ->
            bodyMap.putIfAbsent(body.date, body.copy(id = 0))
        }

        return BackupMergeResult(
            tables = BackupTables(
                userProfile = local.userProfile ?: remote.userProfile,
                weightLogs = weightByDate.values.sortedBy { it.date },
                dailyTargets = targetByDate.values.sortedBy { it.date },
                mealEntries = chosenEntries.values.sortedBy { it.eatenAt },
                foodItems = foodItems,
                mealPlans = planMap.values.sortedWith(
                    compareBy<MealPlanEntity> { it.date }
                        .thenBy { it.mealType.name }
                        .thenBy { it.optionIndex },
                ),
                dishCache = dishMap.values.sortedBy { it.normalizedName },
                bodyMeasurements = bodyMap.values.sortedBy { it.date },
            ),
            remotePreferredEntryIds = remotePreferred,
        )
    }
}
