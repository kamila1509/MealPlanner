package com.kam666.mealplanner.di

import com.kam666.mealplanner.data.remote.ai.AiApiService
import com.kam666.mealplanner.data.remote.ai.FirebaseAiService
import com.kam666.mealplanner.data.repository.AiRepositoryImpl
import com.kam666.mealplanner.domain.repository.AiRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AiModule {

    @Provides
    @Singleton
    fun provideAiApiService(): AiApiService = FirebaseAiService()

    @Provides
    @Singleton
    fun provideAiRepository(impl: AiRepositoryImpl): AiRepository = impl
}
