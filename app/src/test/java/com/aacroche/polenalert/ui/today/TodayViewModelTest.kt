package com.aacroche.polenalert.ui.today

import app.cash.turbine.test
import com.aacroche.polenalert.R
import com.aacroche.polenalert.domain.model.Coordinates
import com.aacroche.polenalert.domain.model.DailyPollen
import com.aacroche.polenalert.domain.model.DataError
import com.aacroche.polenalert.domain.model.DataResult
import com.aacroche.polenalert.domain.model.Place
import com.aacroche.polenalert.domain.model.PollenLevel
import com.aacroche.polenalert.domain.model.PollenReading
import com.aacroche.polenalert.domain.model.PollenType
import com.aacroche.polenalert.domain.usecase.GetMyPollenUseCase
import com.aacroche.polenalert.utils.FakeLocationRepository
import com.aacroche.polenalert.utils.FakePollenRepository
import com.aacroche.polenalert.utils.FakeUserPreferencesRepository
import com.aacroche.polenalert.utils.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakeRepository: FakePollenRepository
    private lateinit var fakePreferencesRepository: FakeUserPreferencesRepository
    private lateinit var fakeLocationRepository: FakeLocationRepository
    private lateinit var getMyPollenUseCase: GetMyPollenUseCase
    private val clock = Clock.fixed(
        Instant.parse("2026-10-27T07:30:00Z"),
        ZoneId.of("Europe/Madrid")      // 08:30 en Madrid
    )

    @Before
    fun setUp() {
        fakeRepository = FakePollenRepository()
        fakePreferencesRepository = FakeUserPreferencesRepository()
        fakeLocationRepository = FakeLocationRepository()
        getMyPollenUseCase = GetMyPollenUseCase(
            fakeRepository,
            fakePreferencesRepository,
            fakeLocationRepository
        )
    }

    @Test
    fun `when repository returns data then emit Loading then Success`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val today = DailyPollen(date = "2023-05-01", readings = listOf(reading))
        val nextDay = DailyPollen(date = "2023-05-02", readings = listOf(reading))
        fakeRepository.result = DataResult.Success(listOf(today, nextDay))
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as TodayUiState.Success
            assertEquals(today, success.today)
            assertEquals(listOf(nextDay), success.nextDays)
        }
    }

    @Test
    fun `when repository returns empty list then emit Loading then OutOfSeason`() = runTest {
        fakeRepository.result = DataResult.Success(emptyList())
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(TodayUiState.OutOfSeason(null), awaitItem())
        }
    }

    @Test
    fun `when repository returns error then emit Loading then Error`() = runTest {
        fakeRepository.result = DataResult.Error(DataError.NO_CONNECTION)
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val errorState = awaitItem() as TodayUiState.Error
            assertEquals(DataError.NO_CONNECTION, errorState.error)
        }
    }

    @Test
    fun `when retry after error then emit Success`() = runTest {
        fakeRepository.result = DataResult.Error(DataError.NO_CONNECTION)
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(TodayUiState.Error(DataError.NO_CONNECTION), awaitItem())

            val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
            val today = DailyPollen(date = "2023-05-01", readings = listOf(reading))
            fakeRepository.result = DataResult.Success(listOf(today))

            viewModel.retry()
            advanceUntilIdle()

            val success = awaitItem() as TodayUiState.Success
            assertEquals(today, success.today)
        }
    }

    @Test
    fun `when repository returns mixed NONE readings then emit Success with filtered readings`() = runTest {
        val grassReading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val alderReading = PollenReading(type = PollenType.ALDER, dailyMean = 0.0, level = PollenLevel.NONE)
        val today = DailyPollen(date = "2023-05-01", readings = listOf(grassReading, alderReading))
        fakeRepository.result = DataResult.Success(listOf(today))
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as TodayUiState.Success
            assertEquals(1, success.today.readings.size)
            assertEquals(grassReading, success.today.readings.first())
        }
    }

    @Test
    fun `when all readings are NONE then emit OutOfSeason`() = runTest {
        val alderReading = PollenReading(type = PollenType.ALDER, dailyMean = 0.0, level = PollenLevel.NONE)
        val birchReading = PollenReading(type = PollenType.BIRCH, dailyMean = 0.0, level = PollenLevel.NONE)
        val today = DailyPollen(date = "2023-05-01", readings = listOf(alderReading, birchReading))
        fakeRepository.result = DataResult.Success(listOf(today))
        fakePreferencesRepository.setAllergy(PollenType.ALDER, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(TodayUiState.OutOfSeason(null), awaitItem())
        }
    }

    @Test
    fun `when there is more than one pollen reading then emit Success with dominant reading`() = runTest {
        val oliveReading = PollenReading(type = PollenType.OLIVE, dailyMean = 30.0, level = PollenLevel.MEDIUM)
        val grassReading = PollenReading(type = PollenType.GRASS, dailyMean = 40.0, level = PollenLevel.LOW)
        val today = DailyPollen(date = "2023-05-01", readings = listOf(oliveReading, grassReading))
        fakeRepository.result = DataResult.Success(listOf(today))
        fakePreferencesRepository.setAllergy(PollenType.OLIVE, true)
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as TodayUiState.Success
            assertEquals(PollenType.OLIVE, success.dominant.type)
        }
    }

    @Test
    fun `when there is more than one pollen with same level reading then emit Success with bigger dailyMean`() = runTest {
        val mugwortReading = PollenReading(type = PollenType.MUGWORT, dailyMean = 5.0, level = PollenLevel.LOW)
        val grassReading = PollenReading(type = PollenType.GRASS, dailyMean = 20.0, level = PollenLevel.LOW)
        val today = DailyPollen(date = "2023-05-01", readings = listOf(mugwortReading, grassReading))
        fakeRepository.result = DataResult.Success(listOf(today))
        fakePreferencesRepository.setAllergy(PollenType.MUGWORT, true)
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as TodayUiState.Success
            assertEquals(PollenType.GRASS, success.dominant.type)
        }
    }

    @Test
    fun `when repository returns data with custom clock then emit Success with correct greeting and date`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val today = DailyPollen(date = "2026-10-27", readings = listOf(reading))
        fakeRepository.result = DataResult.Success(listOf(today))
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as TodayUiState.Success
            assertEquals(R.string.greeting_morning, success.greeting)
            assertEquals(LocalDate.of(2026, 10, 27), success.date)
            assertEquals(null, success.savedAt)
        }
    }

    @Test
    fun `when repository returns data with fetchedAt then emit Success with savedAt`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val today = DailyPollen(date = "2026-10-27", readings = listOf(reading))
        fakeRepository.days.value = listOf(today)
        fakeRepository.fetchedAt.value = Instant.parse("2026-10-27T06:00:00Z")
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as TodayUiState.Success
            assertEquals(LocalDateTime.of(2026, 10, 27, 7, 0), success.savedAt)
        }
    }

    @Test
    fun `when no allergies selected then emit NoAllergies state`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val today = DailyPollen(date = "2026-10-27", readings = listOf(reading))
        fakeRepository.result = DataResult.Success(listOf(today))
        // No allergies set (empty set)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val noAllergies = awaitItem() as TodayUiState.NoAllergies
            assertEquals("", noAllergies.name)
            assertEquals(LocalDate.of(2026, 10, 27), noAllergies.date)
            assertEquals(R.string.greeting_morning, noAllergies.greeting)
        }
    }

    @Test
    fun `when repository has cached data and refresh error then emit Success with isOffline true`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val today = DailyPollen(date = "2023-05-01", readings = listOf(reading))
        fakeRepository.days.value = listOf(today)
        fakeRepository.refreshResult = DataResult.Error(DataError.NO_CONNECTION)
        fakeRepository.refreshGate = CompletableDeferred()
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            val firstSuccess = awaitItem() as TodayUiState.Success
            assertFalse(firstSuccess.isOffline)
            fakeRepository.refreshGate!!.complete(Unit)
            val secondSuccess = awaitItem() as TodayUiState.Success
            assertTrue(secondSuccess.isOffline)
            assertEquals(today, secondSuccess.today)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `when repository returns data with fetchedAt 30 minutes ago then emit Success with savedHoursAgo 0`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val today = DailyPollen(date = "2026-10-27", readings = listOf(reading))
        fakeRepository.days.value = listOf(today)
        fakeRepository.fetchedAt.value = Instant.parse("2026-10-27T07:00:00Z")
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as TodayUiState.Success
            assertEquals(0L, success.savedHoursAgo)
        }
    }

    @Test
    fun `when location permission is missing then emit NoLocation state`() = runTest {
        fakeLocationRepository.hasPermission = false
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val noLocationState = awaitItem() as TodayUiState.NoLocation
            assertEquals("", noLocationState.name)
            assertEquals(LocalDate.of(2026, 10, 27), noLocationState.date)
            assertEquals(R.string.greeting_morning, noLocationState.greeting)
        }
    }

    @Test
    fun `when location permission is granted and onLocationPermissionChange called then transition to Success`() = runTest {
        fakeLocationRepository.hasPermission = false
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val today = DailyPollen(date = "2023-05-01", readings = listOf(reading))
        fakeRepository.result = DataResult.Success(listOf(today))
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertTrue(awaitItem() is TodayUiState.NoLocation)

            // Concede permiso y notifica al ViewModel
            fakeLocationRepository.hasPermission = true
            viewModel.onLocationPermissionChange()
            advanceUntilIdle()

            val successState = awaitItem() as TodayUiState.Success
            assertEquals(today, successState.today)
        }
    }

    @Test
    fun `when location is out of coverage then emit OutOfCoverage state`() = runTest {
        fakeLocationRepository.location = Coordinates(0.0, 0.0)
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(TodayUiState.OutOfCoverage, awaitItem())
        }
    }

    @Test
    fun `when place has region then locationLabel is city and region`() = runTest {
        val coords = Coordinates(37.3891, -5.9845)
        val sevilla = Place(name = "Sevilla", region = "Andalucía", country = "España", coordinates = coords)
        fakePreferencesRepository.setManualPlace(sevilla)
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        fakeRepository.result = DataResult.Success(listOf(DailyPollen(date = "2026-10-27", readings = listOf(reading))))

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as TodayUiState.Success
            assertEquals("Sevilla · Andalucía", success.locationLabel)
        }
    }

    @Test
    fun `when place has no region then locationLabel is city only`() = runTest {
        val coords = Coordinates(37.3891, -5.9845)
        val sevilla = Place(name = "Sevilla", region = null, country = "España", coordinates = coords)
        fakePreferencesRepository.setManualPlace(sevilla)
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)

        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        fakeRepository.result = DataResult.Success(listOf(DailyPollen(date = "2026-10-27", readings = listOf(reading))))

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as TodayUiState.Success
            assertEquals("Sevilla", success.locationLabel)
        }
    }

    @Test
    fun `when error state and place present then error state has locationLabel`() = runTest {
        val coords = Coordinates(37.3891, -5.9845)
        val sevilla = Place(name = "Sevilla", region = "Andalucía", country = "España", coordinates = coords)
        fakePreferencesRepository.setManualPlace(sevilla)
        fakePreferencesRepository.setAllergy(PollenType.GRASS, true)
        fakeRepository.days.value = emptyList()
        fakeRepository.refreshResult = DataResult.Error(DataError.NO_CONNECTION)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val errorState = awaitItem() as TodayUiState.Error
            assertEquals("Sevilla · Andalucía", errorState.locationLabel)
        }
    }

    @Test
    fun `when no allergies state and place present then no allergies state has locationLabel`() = runTest {
        val coords = Coordinates(37.3891, -5.9845)
        val sevilla = Place(name = "Sevilla", region = "Andalucía", country = "España", coordinates = coords)
        fakePreferencesRepository.setManualPlace(sevilla)

        val viewModel = TodayViewModel(getMyPollenUseCase, clock)

        viewModel.uiState.test {
            assertEquals(TodayUiState.Loading, awaitItem())
            advanceUntilIdle()
            val noAllergiesState = awaitItem() as TodayUiState.NoAllergies
            assertEquals("Sevilla · Andalucía", noAllergiesState.locationLabel)
        }
    }
}
