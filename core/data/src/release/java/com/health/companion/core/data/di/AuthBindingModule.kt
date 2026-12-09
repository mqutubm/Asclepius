package com.health.companion.core.data.di

import com.health.companion.core.data.auth.FirebaseAuthClient
import com.health.companion.core.domain.auth.AuthClient
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthBindingModule {
    @Binds
    abstract fun bindAuthClient(implementation: FirebaseAuthClient): AuthClient
}
