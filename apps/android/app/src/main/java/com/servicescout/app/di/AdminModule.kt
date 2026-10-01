package com.servicescout.app.di

import com.servicescout.app.data.repository.AdminRepository
import com.servicescout.app.data.repository.ApiAdminRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Admin screens read the backend's /admin endpoints. Swap in FakeAdminRepository to demo without a backend. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AdminModule {
    @Binds
    @Singleton
    abstract fun bindAdminRepository(impl: ApiAdminRepository): AdminRepository
}
