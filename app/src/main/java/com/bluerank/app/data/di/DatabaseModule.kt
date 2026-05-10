// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.di

import android.content.Context
import androidx.room.Room
import com.bluerank.app.data.db.BlueRankDatabase
import com.bluerank.app.data.db.EventLogDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): BlueRankDatabase =
        Room.databaseBuilder(context, BlueRankDatabase::class.java, BlueRankDatabase.NAME)
            // v0.1 pre-release: schema can change freely; pair with
            // exportSchema=false. Replace with a real Migration list at v1.0.
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideEventLogDao(db: BlueRankDatabase): EventLogDao = db.eventLogDao()
}
