package com.aacroche.polenalert.utils

import com.aacroche.polenalert.domain.model.Coordinates
import com.aacroche.polenalert.domain.model.DailyPollen
import com.aacroche.polenalert.domain.model.DataResult
import com.aacroche.polenalert.domain.model.Place
import com.aacroche.polenalert.domain.model.PollenSnapshot
import com.aacroche.polenalert.domain.model.PollenType
import com.aacroche.polenalert.domain.model.UserPreferences
import com.aacroche.polenalert.domain.repository.GeocodingRepository
import com.aacroche.polenalert.domain.repository.LocationRepository
import com.aacroche.polenalert.domain.repository.PollenRepository
import com.aacroche.polenalert.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import java.time.Instant

class FakePollenRepository : PollenRepository {
    val days = MutableStateFlow<List<DailyPollen>>(emptyList())
    val fetchedAt = MutableStateFlow<Instant?>(null)
    var refreshResult: DataResult<Unit> = DataResult.Success(Unit)
    var refreshGate: CompletableDeferred<Unit>? = null
    var calls = 0

    var result: DataResult<List<DailyPollen>>
        get() = when (val res = refreshResult) {
            is DataResult.Error -> DataResult.Error(res.error)
            is DataResult.Success -> DataResult.Success(days.value)
        }
        set(value) {
            when (value) {
                is DataResult.Success -> {
                    refreshResult = DataResult.Success(Unit)
                    days.value = value.data
                }
                is DataResult.Error -> {
                    refreshResult = DataResult.Error(value.error)
                    days.value = emptyList()
                    fetchedAt.value = null
                }
            }
        }

    var cachedCoordinates: Coordinates? = null
    override suspend fun lastCachedCoordinates(): Coordinates? = cachedCoordinates

    override fun observeDailyPollen(coordinates: com.aacroche.polenalert.domain.model.Coordinates): Flow<PollenSnapshot> =
        combine(days, fetchedAt) { d, f -> PollenSnapshot(d, f) }

    override suspend fun refresh(coordinates: com.aacroche.polenalert.domain.model.Coordinates, force: Boolean): DataResult<Unit> {
        calls++
        refreshGate?.await()
        return refreshResult
    }
}

class FakeUserPreferencesRepository : UserPreferencesRepository {
    private val _preferences = MutableStateFlow(UserPreferences())
    override val preferences: Flow<UserPreferences> = _preferences

    var lastSavedName: String? = null

    override suspend fun setName(name: String) {
        lastSavedName = name
        _preferences.value = _preferences.value.copy(name = name)
    }

    fun setPreferences(prefs: UserPreferences) {
        _preferences.value = prefs
    }

    override suspend fun setAllergy(type: PollenType, enabled: Boolean) {
        val currentAllergies = _preferences.value.allergies.toMutableSet()
        if (enabled) currentAllergies.add(type) else currentAllergies.remove(type)
        _preferences.value = _preferences.value.copy(allergies = currentAllergies)
    }

    override suspend fun setManualPlace(place: Place?) {
        _preferences.value = _preferences.value.copy(manualPlace = place)
    }

    override suspend fun setAlertsEnabled(enabled: Boolean) {
        _preferences.value = _preferences.value.copy(alertsEnabled = enabled)
    }

    override suspend fun setAlertLevel(level: com.aacroche.polenalert.domain.model.PollenLevel) {
        _preferences.value = _preferences.value.copy(alertLevel = level)
    }

    override suspend fun setLastAlertDate(date: java.time.LocalDate) {
        _preferences.value = _preferences.value.copy(lastAlertDate = date)
    }
}

class FakeAlertScheduler : com.aacroche.polenalert.domain.AlertScheduler {
    var scheduled = false
    var runNowCalled = false
    override fun schedule() { scheduled = true }
    override fun cancel() { scheduled = false }
    override fun runNow() { runNowCalled = true }
}

class FakePollenNotifier : com.aacroche.polenalert.domain.model.PollenNotifier {
    var lastAlert: com.aacroche.polenalert.domain.model.PollenAlert? = null
    override fun showPollenAlert(alert: com.aacroche.polenalert.domain.model.PollenAlert) {
        lastAlert = alert
    }
}

class FakeLocationRepository(
    var hasPermission: Boolean = true,
    var location: Coordinates? = Coordinates(40.4168, -3.7038),
    var placeName: Place? = null,
) : LocationRepository {
    var getPlaceNameCalls = 0

    override fun hasLocationPermission(): Boolean = hasPermission
    override suspend fun getCurrentLocation(): Coordinates? = location
    override suspend fun getPlaceName(coordinates: Coordinates): Place? {
        getPlaceNameCalls++
        return placeName
    }
}

class FakeGeocodingRepository : GeocodingRepository {
    var calls = 0
    var lastQuery: String? = null
    var result: DataResult<List<Place>> = DataResult.Success(emptyList())

    override suspend fun search(query: String, language: String): DataResult<List<Place>> {
        calls++
        lastQuery = query
        return result
    }
}

