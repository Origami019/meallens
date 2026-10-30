package io.github.origami019.meallens.di

import android.content.Context
import android.util.Base64
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.origami019.meallens.domain.ai.TestImage
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TestImageModule {
    @Provides
    @Singleton
    fun provideTestImage(@ApplicationContext context: Context): TestImage {
        val bytes = context.assets.open("test_meal.jpg").use { it.readBytes() }
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return TestImage("data:image/jpeg;base64,$encoded")
    }
}
