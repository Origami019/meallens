package io.github.origami019.meallens.testing

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.origami019.meallens.data.repository.AiSettingsRepository
import io.github.origami019.meallens.data.repository.ProfileRepository
import io.github.origami019.meallens.domain.ai.VisionAnalyzer
import io.github.origami019.meallens.domain.plan.PlanGenerator

/**
 * Debug-only test entry point. It exposes the same Hilt singletons used by the
 * production UI so the M9-03 regression can use the user's encrypted API key
 * and selected model without reading secrets outside the app process.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface M903EntryPoint {
    fun visionAnalyzer(): VisionAnalyzer
    fun planGenerator(): PlanGenerator
    fun profileRepository(): ProfileRepository
    fun settingsRepository(): AiSettingsRepository
}
