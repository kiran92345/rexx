package com.rexx.agent.feature.activation

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ActivationModule {

    /**
     * Inspects assets/kws/ and provides PendingLicenseSherpaOnnxEngine until
     * commercially cleared sherpa-onnx weights + native AAR pass licensing & 16 KB ELF checks.
     */
    @Provides
    @Singleton
    fun provideWakeWordEngine(
        @ApplicationContext context: Context
    ): WakeWordEngine = PendingLicenseSherpaOnnxEngine(
        assetReport = KwsAssetInspector.inspectAssets(context.assets)
    )
}
