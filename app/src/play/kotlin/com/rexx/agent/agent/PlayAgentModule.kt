package com.rexx.agent.agent

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlayAgentModule {
    @Binds
    @Singleton
    abstract fun bindAgentRunner(impl: PlayAgentRunner): AgentRunner
}
