package com.rexx.agent.core.data

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataProvideModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    @Provides
    @Singleton
    fun provideRexxDatabase(@ApplicationContext context: Context): RexxDatabase =
        Room.databaseBuilder(context, RexxDatabase::class.java, "rexx_local.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideHistoryDao(db: RexxDatabase): HistoryDao = db.historyDao()

    @Provides
    fun provideRoutineDao(db: RexxDatabase): RoutineDao = db.routineDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindModule {

    @Binds
    @Singleton
    abstract fun bindCrashReporter(impl: ZeroPiiCrashReporter): CrashReporter

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: FirebaseAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindCloudSyncRepository(impl: FirebaseFirestoreSyncRepository): CloudSyncRepository
}
