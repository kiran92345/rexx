package com.rexx.agent.feature.activation

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ActivationModule {

    /**
     * Swap PendingLicenseSherpaOnnxEngine for a cleared sherpa-onnx implementation
     * once commercial wake-word model weights pass licensing & 16 KB ELF verification.
     */
    @Provides
    @Singleton
    fun provideWakeWordEngine(): WakeWordEngine = PendingLicenseSherpaOnnxEngine()
}
