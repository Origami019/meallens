package io.github.origami019.meallens.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.origami019.meallens.data.ai.AiCallLogger
import io.github.origami019.meallens.data.ai.OpenAiCompatibleClient
import io.github.origami019.meallens.data.ai.RoomAiCallLogger
import io.github.origami019.meallens.domain.ai.AiClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {
    @Binds
    @Singleton
    abstract fun bindAiClient(impl: OpenAiCompatibleClient): AiClient

    @Binds
    @Singleton
    abstract fun bindAiCallLogger(impl: RoomAiCallLogger): AiCallLogger
}
