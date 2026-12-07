package io.github.origami019.meallens.testing

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.domain.plan.PlanGenerationResult

@RunWith(AndroidJUnit4::class)
class M903PlanEvalTest {
    @Test
    fun runPlanRegression() = runBlocking {
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        val entry = EntryPointAccessors.fromApplication(appContext, M903EntryPoint::class.java)
        val args = InstrumentationRegistry.getArguments()
        val provider = runCatching {
            AiProvider.valueOf(args.getString("provider") ?: AiProvider.DEEPSEEK.name)
        }.getOrDefault(AiProvider.DEEPSEEK)
        val runs = (args.getString("runs")?.toIntOrNull() ?: 10).coerceIn(1, 10)
        entry.settingsRepository().selectProvider(provider)
        val date = LocalDate.now().toString()
        val targetReady = entry.profileRepository().ensureTodayTarget(date)
        val generator = entry.planGenerator()
        if (!targetReady) {
            val output = File(appContext.getExternalFilesDir(null), "m903_plan_results_missing_target.json")
            output.writeText("""{"date":"$date","target_ready":false}""", Charsets.UTF_8)
            return@runBlocking
        }
        val results = JSONArray()

        repeat(runs) { index ->
            val record = JSONObject()
                .put("run", index + 1)
                .put("date", date)
                .put("provider", provider.name)
            val started = System.currentTimeMillis()
            when (val result = generator.generate(date)) {
                is PlanGenerationResult.Success -> {
                    val day = result.day
                    val meals = JSONArray()
                    day.meals.forEach { meal ->
                        val options = JSONArray()
                        meal.options.forEach { option ->
                            options.put(
                                JSONObject()
                                    .put("title", option.title)
                                    .put("kcal", option.kcal)
                                    .put("protein_g", option.proteinG)
                                    .put("fat_g", option.fatG)
                                    .put("carb_g", option.carbG),
                            )
                        }
                        meals.put(
                            JSONObject()
                                .put("type", meal.type.name)
                                .put("kcal_target", meal.kcalTarget)
                                .put("options", options),
                        )
                    }
                    record
                        .put("outcome", "success")
                        .put("source", day.source.name)
                        .put("model", day.model)
                        .put("prompt_version", day.promptVersion)
                        .put("meals", meals)
                        .put("combo_max_deviation_pct", comboMaxDeviation(day))
                }

                is PlanGenerationResult.OfflineFallback ->
                    record.put("outcome", "offline").put("model", result.day?.model)

                is PlanGenerationResult.Failure ->
                    record
                        .put("outcome", "failure")
                        .put("error", result.error::class.java.simpleName)
                        .put("message", result.error.message.orEmpty())
            }
            record.put("latency_ms", System.currentTimeMillis() - started)
            results.put(record)
            delay(1_500)
        }

        val suffix = "${provider.name.lowercase()}_$runs"
        val output = File(appContext.getExternalFilesDir(null), "m903_plan_results_$suffix.json")
        output.writeText(results.toString(2), Charsets.UTF_8)
        assertTrue("result file missing", output.isFile && output.length() > 0)
        assertTrue("expected $runs plan rows", results.length() == runs)
    }

    private fun comboMaxDeviation(day: io.github.origami019.meallens.domain.plan.PlanDay): Double {
        if (day.meals.size != 3) return 100.0
        val target = day.meals.sumOf { it.kcalTarget }.toDouble()
        if (target <= 0) return 100.0
        var max = 0.0
        for (b in day.meals[0].options) {
            for (l in day.meals[1].options) {
                for (d in day.meals[2].options) {
                    val total = (b.kcal + l.kcal + d.kcal).toDouble()
                    max = maxOf(max, abs(total - target) / target * 100.0)
                }
            }
        }
        return max
    }
}
