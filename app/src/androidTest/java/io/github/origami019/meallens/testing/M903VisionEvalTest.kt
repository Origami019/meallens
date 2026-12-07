package io.github.origami019.meallens.testing

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import io.github.origami019.meallens.data.local.AiProvider
import io.github.origami019.meallens.data.local.MealType
import io.github.origami019.meallens.domain.ai.VisionOutcome

@RunWith(AndroidJUnit4::class)
class M903VisionEvalTest {
    @Test
    fun runVisionRegression() = runBlocking {
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        val entry = EntryPointAccessors.fromApplication(appContext, M903EntryPoint::class.java)
        val settings = entry.settingsRepository()
        val aiProvider = InstrumentationRegistry.getArguments()
            .getString("provider")
            ?.let { AiProvider.valueOf(it) }
            ?: AiProvider.QWEN
        settings.selectProvider(aiProvider)
        val snapshot = settings.load()
        val provider = snapshot.providers.first { it.catalog.provider == aiProvider }
        val analyzer = entry.visionAnalyzer()

        val testAssets = InstrumentationRegistry.getInstrumentation().context.assets
        val onlyIds = InstrumentationRegistry.getArguments()
            .getString("ids")
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
        val manifest = JSONObject(
            testAssets.open("m903/manifest.json").bufferedReader(Charsets.UTF_8).use { it.readText() },
        )
        val images = manifest.getJSONArray("images")
        val results = JSONArray()

        for (i in 0 until images.length()) {
            val image = images.getJSONObject(i)
            val id = image.getString("id")
            if (onlyIds != null && id !in onlyIds) continue
            val assetName = image.getString("file")
            val truthKcal = image.optInt("kcal")
            val record = JSONObject()
                .put("id", id)
                .put("category", image.optString("category"))
                .put("truth_kcal", truthKcal)
                .put("provider", aiProvider.name)
                .put("model", provider.modelId)
                .put("prompt_version", "vision-v1")
            val started = System.currentTimeMillis()
            try {
                val bytes = testAssets.open("m903/$assetName").use { it.readBytes() }
                val dataUrl = "data:image/jpeg;base64," +
                    Base64.encodeToString(bytes, Base64.NO_WRAP)
                when (val outcome = analyzer.analyze(dataUrl, MealType.LUNCH)) {
                    is VisionOutcome.Success -> {
                        val a = outcome.analysis
                        val items = JSONArray()
                        a.items.forEach { item ->
                            items.put(
                                JSONObject()
                                    .put("name", item.name)
                                    .put("grams", item.grams)
                                    .put("kcal", item.kcal)
                                    .put("protein_g", item.proteinG)
                                    .put("fat_g", item.fatG)
                                    .put("carb_g", item.carbG),
                            )
                        }
                        record
                            .put("outcome", "success")
                            .put("dish", a.dishName)
                            .put("total_kcal", a.totalKcal)
                            .put("range_low", a.rangeLow)
                            .put("range_high", a.rangeHigh)
                            .put("confidence", a.confidence)
                            .put("needs_review", a.needsReview)
                            .put("items", items)
                    }

                    VisionOutcome.NotFood -> record.put("outcome", "not_food")
                }
            } catch (e: Exception) {
                record
                    .put("outcome", "error")
                    .put("error", e::class.java.simpleName)
                    .put("message", e.message.orEmpty())
            }
            record.put("latency_ms", System.currentTimeMillis() - started)
            results.put(record)
            delay(1_200)
        }

        val suffix = if (onlyIds == null) "_${aiProvider.name.lowercase()}" else "_${aiProvider.name.lowercase()}_rerun"
        val output = File(appContext.getExternalFilesDir(null), "m903_vision_results$suffix.json")
        output.writeText(results.toString(2), Charsets.UTF_8)
        assertTrue("result file missing", output.isFile && output.length() > 0)
        val expectedRows = onlyIds?.size ?: 20
        assertTrue("expected $expectedRows result rows", results.length() == expectedRows)
    }
}
