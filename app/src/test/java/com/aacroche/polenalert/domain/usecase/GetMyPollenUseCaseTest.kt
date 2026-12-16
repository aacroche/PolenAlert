package com.aacroche.polenalert.domain.usecase

import app.cash.turbine.test
import com.aacroche.polenalert.domain.model.Coordinates
import com.aacroche.polenalert.domain.model.DailyPollen
import com.aacroche.polenalert.domain.model.DataError
import com.aacroche.polenalert.domain.model.DataResult
import com.aacroche.polenalert.domain.model.Place
import com.aacroche.polenalert.domain.model.PollenLevel
import com.aacroche.polenalert.domain.model.PollenReading
import com.aacroche.polenalert.domain.model.PollenType
import com.aacroche.polenalert.domain.model.UserPreferences
import com.aacroche.polenalert.utils.FakeLocationRepository
import com.aacroche.polenalert.utils.FakePollenRepository
import com.aacroche.polenalert.utils.FakeUserPreferencesRepository
import com.aacroche.polenalert.utils.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GetMyPollenUseCaseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakePollenRepository: FakePollenRepository
    private lateinit var fakePreferencesRepository: FakeUserPreferencesRepository
    private lateinit var fakeLocationRepository: FakeLocationRepository
    private lateinit var getMyPollenUseCase: GetMyPollenUseCase

    @Before
    fun setUp() {
        fakePollenRepository = FakePollenRepository()
        fakePreferencesRepository = FakeUserPreferencesRepository()
        fakeLocationRepository = FakeLocationRepository()
        getMyPollenUseCase = GetMyPollenUseCase(
            fakePollenRepository,
            fakePreferencesRepository,
            fakeLocationRepository
        )
    }

    @Test
    fun `when location permission is missing then emit LocationPermissionRequired and pollenRepository calls is 0`() = runTest {
        fakeLocationRepository.hasPermission = false
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.LocationPermissionRequired
            assertEquals("Test", item.name)
            assertEquals(0, fakePollenRepository.calls)
        }
    }

    @Test
    fun `refresh error has priority over no allergies`() = runTest {
        fakePollenRepository.refreshResult = DataResult.Error(DataError.NO_CONNECTION)
        assertTrue(getMyPollenUseCase().first { it !is MyPollenResult.Loading } is MyPollenResult.Error)
    }

    @Test
    fun `when no allergies selected then emit NoAllergiesSelected`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val dailyPollen = DailyPollen(date = "2026-10-27", readings = listOf(reading))
        fakePollenRepository.days.value = listOf(dailyPollen)
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = emptySet()))

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.NoAllergiesSelected
            assertEquals("Test", item.name)
        }
    }

    @Test
    fun `when olive selected then filter days to only contain olive readings`() = runTest {
        val oliveReading = PollenReading(type = PollenType.OLIVE, dailyMean = 30.0, level = PollenLevel.MEDIUM)
        val grassReading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val dailyPollen = DailyPollen(date = "2026-10-27", readings = listOf(oliveReading, grassReading))
        fakePollenRepository.days.value = listOf(dailyPollen)
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Data
            assertEquals("Test", item.name)
            assertEquals(1, item.days.first().readings.size)
            assertEquals(PollenType.OLIVE, item.days.first().readings.first().type)
        }
    }

    @Test
    fun `when repository returns error then emit Error`() = runTest {
        fakePollenRepository.refreshResult = DataResult.Error(DataError.NO_CONNECTION)
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Error
            assertEquals("Test", item.name)
            assertEquals(DataError.NO_CONNECTION, item.error)
        }
    }

    @Test
    fun `when preferences change then emit new result and api called only once`() = runTest {
        val oliveReading = PollenReading(type = PollenType.OLIVE, dailyMean = 30.0, level = PollenLevel.MEDIUM)
        val grassReading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val dailyPollen = DailyPollen(date = "2026-10-27", readings = listOf(oliveReading, grassReading))
        fakePollenRepository.days.value = listOf(dailyPollen)
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = emptySet()))

        getMyPollenUseCase().test {
            // Initial emit: No allergies
            val firstItem = awaitItem() as MyPollenResult.NoAllergiesSelected
            assertEquals("Test", firstItem.name)

            // Change preferences to include OLIVE
            fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))

            // Second emit: Filtered data with OLIVE only
            val secondItem = awaitItem() as MyPollenResult.Data
            assertEquals(1, secondItem.days.first().readings.size)
            assertEquals(PollenType.OLIVE, secondItem.days.first().readings.first().type)

            // Verify API refresh was called exactly once
            assertEquals(1, fakePollenRepository.calls)
        }
    }

    @Test
    fun `when multiple allergies selected then filter days to contain matching readings`() = runTest {
        val oliveReading = PollenReading(type = PollenType.OLIVE, dailyMean = 30.0, level = PollenLevel.MEDIUM)
        val grassReading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val mugwortReading = PollenReading(type = PollenType.MUGWORT, dailyMean = 5.0, level = PollenLevel.LOW)
        val dailyPollen = DailyPollen(date = "2026-10-27", readings = listOf(oliveReading, grassReading, mugwortReading))
        fakePollenRepository.days.value = listOf(dailyPollen)
        fakePreferencesRepository.setPreferences(
            UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE, PollenType.GRASS))
        )

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Data
            assertEquals("Test", item.name)
            val filteredTypes = item.days.first().readings.map { it.type }
            assertEquals(listOf(PollenType.OLIVE, PollenType.GRASS), filteredTypes)
        }
    }

    @Test
    fun `when selected allergy is not in readings then return empty readings for day`() = runTest {
        val grassReading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val dailyPollen = DailyPollen(date = "2026-10-27", readings = listOf(grassReading))
        fakePollenRepository.days.value = listOf(dailyPollen)
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Data
            assertEquals("Test", item.name)
            assertEquals(0, item.days.first().readings.size)
        }
    }

    @Test
    fun `when user updates name then emit updated name in result`() = runTest {
        val oliveReading = PollenReading(type = PollenType.OLIVE, dailyMean = 30.0, level = PollenLevel.MEDIUM)
        val dailyPollen = DailyPollen(date = "2026-10-27", readings = listOf(oliveReading))
        fakePollenRepository.days.value = listOf(dailyPollen)
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Alice", allergies = setOf(PollenType.OLIVE)))

        getMyPollenUseCase().test {
            val firstItem = awaitItem() as MyPollenResult.Data
            assertEquals("Alice", firstItem.name)

            fakePreferencesRepository.setName("Bob")

            val secondItem = awaitItem() as MyPollenResult.Data
            assertEquals("Bob", secondItem.name)
        }
    }

    @Test
    fun `when 4 days of pollen data returned then filter readings for all 4 days`() = runTest {
        val oliveReading = PollenReading(type = PollenType.OLIVE, dailyMean = 30.0, level = PollenLevel.MEDIUM)
        val grassReading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)

        val dailyData = listOf(
            DailyPollen(date = "2026-10-27", readings = listOf(oliveReading, grassReading)),
            DailyPollen(date = "2026-10-28", readings = listOf(oliveReading, grassReading)),
            DailyPollen(date = "2026-10-29", readings = listOf(oliveReading, grassReading)),
            DailyPollen(date = "2026-10-30", readings = listOf(oliveReading, grassReading))
        )
        fakePollenRepository.days.value = dailyData
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Data
            assertEquals(4, item.days.size)
            item.days.forEach { day ->
                assertEquals(1, day.readings.size)
                assertEquals(PollenType.OLIVE, day.readings.first().type)
            }
        }
    }

    @Test
    fun `cache is visible before network completes`() = runTest {
        val oliveReading = PollenReading(type = PollenType.OLIVE, dailyMean = 30.0, level = PollenLevel.MEDIUM)
        val dailyPollen = DailyPollen(date = "2026-10-27", readings = listOf(oliveReading))
        fakePollenRepository.days.value = listOf(dailyPollen)
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))
        fakePollenRepository.refreshGate = CompletableDeferred()

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Data
            assertEquals("Test", item.name)
            assertFalse(item.isOffline)
        }
    }

    @Test
    fun `cache with error emits data with isOffline true`() = runTest {
        val oliveReading = PollenReading(type = PollenType.OLIVE, dailyMean = 30.0, level = PollenLevel.MEDIUM)
        val dailyPollen = DailyPollen(date = "2026-10-27", readings = listOf(oliveReading))
        fakePollenRepository.days.value = listOf(dailyPollen)
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))
        fakePollenRepository.refreshResult = DataResult.Error(DataError.NO_CONNECTION)
        fakePollenRepository.refreshGate = CompletableDeferred()

        getMyPollenUseCase().test {
            assertFalse((awaitItem() as MyPollenResult.Data).isOffline)   // caché mientras refresca
            fakePollenRepository.refreshGate!!.complete(Unit)
            assertTrue((awaitItem() as MyPollenResult.Data).isOffline)    // falla la red → aviso
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `no cache with error emits error`() = runTest {
        fakePollenRepository.days.value = emptyList()
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))
        fakePollenRepository.refreshResult = DataResult.Error(DataError.NO_CONNECTION)

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Error
            assertEquals("Test", item.name)
            assertEquals(DataError.NO_CONNECTION, item.error)
        }
    }

    @Test
    fun `no cache and refreshing emits loading`() = runTest {
        fakePollenRepository.days.value = emptyList()
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))
        fakePollenRepository.refreshGate = CompletableDeferred()

        getMyPollenUseCase().test {
            val item = awaitItem()
            assertEquals(MyPollenResult.Loading, item)
        }
    }

    @Test
    fun `when manual place is set then result place is manualPlace and getPlaceName is not called`() = runTest {
        val sevilla = Place(
            name = "Sevilla",
            region = "Andalucía",
            country = "España",
            coordinates = Coordinates(37.3891, -5.9845)
        )
        fakePreferencesRepository.setManualPlace(sevilla)
        fakePreferencesRepository.setPreferences(
            UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE), manualPlace = sevilla)
        )

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Data
            assertEquals(sevilla, item.place)
            assertEquals(0, fakeLocationRepository.getPlaceNameCalls)
        }
    }

    @Test
    fun `when gps location with place name then place name is Madrid`() = runTest {
        val coords = Coordinates(40.4168, -3.7038)
        val madrid = Place(name = "Madrid", region = "Comunidad de Madrid", country = "España", coordinates = coords)
        fakeLocationRepository.location = coords
        fakeLocationRepository.placeName = madrid
        fakePreferencesRepository.setPreferences(
            UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE), manualPlace = null)
        )

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Data
            assertEquals("Madrid", item.place?.name)
        }
    }

    @Test
    fun `when gps location without place name then emits data with empty place name`() = runTest {
        val coords = Coordinates(40.4168, -3.7038)
        val reading = PollenReading(type = PollenType.OLIVE, dailyMean = 30.0, level = PollenLevel.MEDIUM)
        fakePollenRepository.days.value = listOf(DailyPollen(date = "2026-10-27", readings = listOf(reading)))
        fakeLocationRepository.location = coords
        fakeLocationRepository.placeName = null
        fakePreferencesRepository.setPreferences(
            UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE), manualPlace = null)
        )

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Data
            assertEquals("", item.place?.name)
            assertEquals(1, item.days.size)
        }
    }

    @Test
    fun `when location permission missing then place is null in LocationPermissionRequired`() = runTest {
        fakeLocationRepository.hasPermission = false
        fakePreferencesRepository.setPreferences(
            UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE), manualPlace = null)
        )

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.LocationPermissionRequired
            assertEquals(null, item.place)
        }
    }

    @Test
    fun `when no allergies selected and place exists then NoAllergiesSelected includes place`() = runTest {
        val coords = Coordinates(40.4168, -3.7038)
        val madrid = Place(name = "Madrid", region = "Comunidad de Madrid", country = "España", coordinates = coords)
        fakeLocationRepository.location = coords
        fakeLocationRepository.placeName = madrid
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = emptySet()))

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.NoAllergiesSelected
            assertEquals(madrid, item.place)
        }
    }

    @Test
    fun `when error on refresh with no cache then Error includes place`() = runTest {
        val coords = Coordinates(40.4168, -3.7038)
        val madrid = Place(name = "Madrid", region = "Comunidad de Madrid", country = "España", coordinates = coords)
        fakeLocationRepository.location = coords
        fakeLocationRepository.placeName = madrid
        fakePollenRepository.days.value = emptyList()
        fakePollenRepository.refreshResult = DataResult.Error(DataError.NO_CONNECTION)
        fakePreferencesRepository.setPreferences(UserPreferences(name = "Test", allergies = setOf(PollenType.OLIVE)))

        getMyPollenUseCase().test {
            val item = awaitItem() as MyPollenResult.Error
            assertEquals(madrid, item.place)
            assertEquals(DataError.NO_CONNECTION, item.error)
        }
    }
}
