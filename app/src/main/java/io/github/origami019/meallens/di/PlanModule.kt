package io.github.origami019.meallens.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.origami019.meallens.domain.plan.StarterPlanProvider
import io.github.origami019.meallens.domain.plan.StarterPlanSource
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlanModule {
    @Binds
    @Singleton
    abstract fun bindStarterPlanSource(impl: StarterPlanProvider): StarterPlanSource
}
