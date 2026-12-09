package com.health.companion.core.data.di

import android.content.Context
import androidx.room.Room
import com.health.companion.core.data.BuildConfig
import com.health.companion.core.ai.service.CompositeHealthAiService
import com.health.companion.core.ai.service.DemoOpenAiGateway
import com.health.companion.core.ai.service.HealthAiService
import com.health.companion.core.ai.service.LocalSupportModel
import com.health.companion.core.ai.service.MedicalKnowledgeBase
import com.health.companion.core.data.repository.DefaultChatRepository
import com.health.companion.core.data.repository.DefaultHealthRepository
import com.health.companion.core.data.repository.DefaultMedicationRepository
import com.health.companion.core.data.repository.ReportsRepositoryImpl
import com.health.companion.core.database.CompanionDatabase
import com.health.companion.core.database.dao.ChatDao
import com.health.companion.core.database.dao.HealthDao
import com.health.companion.core.database.dao.LogDao
import com.health.companion.core.database.dao.MedicationDao
import com.health.companion.core.database.dao.ReportsDao
import com.health.companion.core.domain.repository.ChatRepository
import com.health.companion.core.domain.repository.HealthRepository
import com.health.companion.core.domain.repository.MedicationRepository
import com.health.companion.core.domain.repository.ReportsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindHealthRepository(implementation: DefaultHealthRepository): HealthRepository

    @Binds
    @Singleton
    abstract fun bindChatRepository(implementation: DefaultChatRepository): ChatRepository

    @Binds
    @Singleton
    abstract fun bindReportsRepository(implementation: ReportsRepositoryImpl): ReportsRepository

    @Binds
    @Singleton
    abstract fun bindMedicationRepository(implementation: DefaultMedicationRepository): MedicationRepository

    @Binds
    @Singleton
    abstract fun bindHealthAiService(implementation: CompositeHealthAiService): HealthAiService
}

@Module
@InstallIn(SingletonComponent::class)
object DataProvideModule {
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): CompanionDatabase = Room.databaseBuilder(
        context,
        CompanionDatabase::class.java,
        if (BuildConfig.DEBUG) "ai_health_companion_demo.db" else "ai_health_companion.db",
    ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideHealthDao(database: CompanionDatabase): HealthDao = database.healthDao()

    @Provides
    fun provideChatDao(database: CompanionDatabase): ChatDao = database.chatDao()

    @Provides
    fun provideMedicationDao(database: CompanionDatabase): MedicationDao = database.medicationDao()

    @Provides
    fun provideReportsDao(database: CompanionDatabase): ReportsDao = database.reportsDao()

    @Provides
    fun provideLogDao(database: CompanionDatabase): LogDao = database.logDao()

    @Provides
    @Singleton
    fun provideFirebaseAuth(): com.google.firebase.auth.FirebaseAuth =
        com.google.firebase.auth.FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideOpenAiGateway(): DemoOpenAiGateway = DemoOpenAiGateway()

    @Provides
    @Singleton
    fun provideLocalSupportModel(): LocalSupportModel = LocalSupportModel()

    @Provides
    @Singleton
    fun provideMedicalKnowledgeBase(): MedicalKnowledgeBase = MedicalKnowledgeBase()

    @Provides
    @Singleton
    @Named("nvidiaApiKey")
    fun provideNvidiaApiKey(): String = com.health.companion.core.data.BuildConfig.NVIDIA_API_KEY

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()
}
