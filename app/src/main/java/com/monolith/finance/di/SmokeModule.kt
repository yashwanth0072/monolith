package com.monolith.finance.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

data class SmokeToken(val value: String)

@Module
@InstallIn(SingletonComponent::class)
object SmokeModule {
    @Provides
    @Singleton
    fun provideSmokeToken(): SmokeToken = SmokeToken("monolith-hilt-smoke-ok")
}
