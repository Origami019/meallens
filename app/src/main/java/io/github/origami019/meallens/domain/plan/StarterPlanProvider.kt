package io.github.origami019.meallens.domain.plan

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.origami019.meallens.data.local.DailyTargetEntity
import io.github.origami019.meallens.data.local.UserProfileEntity
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StarterPlanProvider @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : StarterPlanSource {
    override fun forDate(
        date: String,
        target: DailyTargetEntity,
        profile: UserProfileEntity?,
    ): PlanDay? {
        val raw = try {
            context.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: IOException) {
            return null
        }
        return StarterPlanParser.parse(
            raw = raw,
            date = date,
            target = target,
            profile = profile,
        )
    }

    private companion object {
        const val ASSET = "starter_plans.json"
    }
}
