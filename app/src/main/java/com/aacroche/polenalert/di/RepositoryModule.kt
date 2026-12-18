package com.aacroche.polenalert.di

import com.aacroche.polenalert.data.notifications.AndroidPollenNotifier
import com.aacroche.polenalert.data.preferences.UserPreferencesRepositoryImpl
import com.aacroche.polenalert.data.repository.GeocodingRepositoryImpl
import com.aacroche.polenalert.data.repository.LocationRepositoryImpl
import com.aacroche.polenalert.data.repository.PollenRepositoryImpl
import com.aacroche.polenalert.data.work.WorkManagerAlertScheduler
import com.aacroche.polenalert.domain.AlertScheduler
import com.aacroche.polenalert.domain.model.PollenNotifier
import com.aacroche.polenalert.domain.repository.GeocodingRepository
import com.aacroche.polenalert.domain.repository.LocationRepository
import com.aacroche.polenalert.domain.repository.PollenRepository
import com.aacroche.polenalert.domain.repository.UserPreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import jakarta.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindPollenRepository(pollenRepository: PollenRepositoryImpl): PollenRepository

    @Binds
    @Singleton
    abstract fun bindGeocodingRepository(geocodingRepository: GeocodingRepositoryImpl): GeocodingRepository

    @Binds
    @Singleton
    abstract fun bindLocationRepository(locationRepositoryImpl: LocationRepositoryImpl): LocationRepository

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(userPreferencesRepository: UserPreferencesRepositoryImpl): UserPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindAndroidPollenNotifier(androidPollenNotifier: AndroidPollenNotifier): PollenNotifier

    @Binds
    @Singleton
    abstract fun bindAlertScheduler(workManagerAlertScheduler: WorkManagerAlertScheduler): AlertScheduler
}