package com.servicescout.app.di

import com.servicescout.app.data.repository.AdminRepository
import com.servicescout.app.data.repository.FakeAdminRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Admin screens use sample data until the backend has admin endpoints; bind a real implementation here then. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AdminModule {
    @Binds
    @Singleton
    abstract fun bindAdminRepository(impl: FakeAdminRepository): AdminRepository
}
