package com.health.companion.core.device.di

import com.health.companion.core.common.AppDispatchers
import com.health.companion.core.common.DefaultAppDispatchers
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DeviceProvideModule {
    @Provides
    @Singleton
    fun provideDispatchers(): AppDispatchers = DefaultAppDispatchers
}