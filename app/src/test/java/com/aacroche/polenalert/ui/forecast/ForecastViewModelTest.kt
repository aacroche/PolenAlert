package com.aacroche.polenalert.ui.forecast

import app.cash.turbine.test
import com.aacroche.polenalert.R
import com.aacroche.polenalert.domain.model.DailyPollen
import com.aacroche.polenalert.domain.model.DataError
import com.aacroche.polenalert.domain.model.DataResult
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
class ForecastViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakeRepository: FakePollenRepository
    private lateinit var userPreferencesRepository: FakeUserPreferencesRepository
    private lateinit var fakeLocationRepository: FakeLocationRepository
    private lateinit var getMyPollen: GetMyPollenUseCase

    private val clock = Clock.fixed(
        Instant.parse("2026-10-27T07:30:00Z"),
        ZoneId.of("Europe/Madrid")      // 08:30 en Madrid
    )

    @Before
    fun setUp() {
        fakeRepository = FakePollenRepository()
        userPreferencesRepository = FakeUserPreferencesRepository()
        fakeLocationRepository = FakeLocationRepository()
        getMyPollen = GetMyPollenUseCase(
            fakeRepository,
            userPreferencesRepository,
            fakeLocationRepository
        )
    }

    @Test
    fun `when repository returns required days of data then emit Loading then Success`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val dailyData = listOf(
            DailyPollen(date = "2023-05-01", readings = listOf(reading)),
            DailyPollen(date = "2023-05-02", readings = listOf(reading)),
            DailyPollen(date = "2023-05-03", readings = listOf(reading)),
            DailyPollen(date = "2023-05-04", readings = listOf(reading))
        )
        fakeRepository.result = DataResult.Success(dailyData)
        userPreferencesRepository.setAllergy(PollenType.GRASS, true)
        userPreferencesRepository.setName("Ana")


        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as ForecastUiState.Success
            assertEquals(4, success.days.size)
            assertEquals(LocalDate.of(2023, 5, 1), success.days.first())
            assertEquals(1, success.forecasts.size)
            assertEquals(PollenType.GRASS, success.forecasts.first().type)
        }
    }

    @Test
    fun `when repository returns fewer than required days then emit Loading then Empty`() = runTest {
        userPreferencesRepository.setAllergy(PollenType.GRASS, true)
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val dailyData = listOf(
            DailyPollen(date = "2023-05-01", readings = listOf(reading)),
            DailyPollen(date = "2023-05-02", readings = listOf(reading))
        )
        fakeRepository.result = DataResult.Success(dailyData)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(ForecastUiState.Empty, awaitItem())
        }
    }

    @Test
    fun `when toForecasts returns empty list then emit Loading then Empty`() = runTest {
        userPreferencesRepository.setAllergy(PollenType.GRASS, true)
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 0.0, level = PollenLevel.NONE)
        val dailyData = listOf(
            DailyPollen(date = "2023-05-01", readings = listOf(reading)),
            DailyPollen(date = "2023-05-02", readings = listOf(reading)),
            DailyPollen(date = "2023-05-03", readings = listOf(reading)),
            DailyPollen(date = "2023-05-04", readings = listOf(reading))
        )
        fakeRepository.result = DataResult.Success(dailyData)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(ForecastUiState.Empty, awaitItem())
        }
    }

    @Test
    fun `when repository returns error then emit Loading then Error`() = runTest {
        userPreferencesRepository.setAllergy(PollenType.GRASS, true)
        fakeRepository.result = DataResult.Error(DataError.NO_CONNECTION)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            val errorState = awaitItem() as ForecastUiState.Error
            assertEquals(DataError.NO_CONNECTION, errorState.error)
        }
    }

    @Test
    fun `when retry after error then emit Success`() = runTest {
        userPreferencesRepository.setAllergy(PollenType.GRASS, true)
        fakeRepository.result = DataResult.Error(DataError.NO_CONNECTION)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(ForecastUiState.Error(DataError.NO_CONNECTION), awaitItem())

            val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
            val dailyData = listOf(
                DailyPollen(date = "2023-05-01", readings = listOf(reading)),
                DailyPollen(date = "2023-05-02", readings = listOf(reading)),
                DailyPollen(date = "2023-05-03", readings = listOf(reading)),
                DailyPollen(date = "2023-05-04", readings = listOf(reading))
            )
            fakeRepository.result = DataResult.Success(dailyData)

            viewModel.retry()
            advanceUntilIdle()

            val success = awaitItem() as ForecastUiState.Success
            assertEquals(4, success.days.size)
        }
    }

    @Test
    fun `when repository returns data with fetchedAt then emit Success with savedAt`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val dailyData = listOf(
            DailyPollen(date = "2023-05-01", readings = listOf(reading)),
            DailyPollen(date = "2023-05-02", readings = listOf(reading)),
            DailyPollen(date = "2023-05-03", readings = listOf(reading)),
            DailyPollen(date = "2023-05-04", readings = listOf(reading))
        )
        fakeRepository.days.value = dailyData
        fakeRepository.fetchedAt.value = Instant.parse("2026-10-27T06:00:00Z")
        userPreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as ForecastUiState.Success
            assertEquals(LocalDateTime.of(2026, 10, 27, 7, 0), success.savedAt)
        }
    }

    @Test
    fun `when no allergies selected then emit NoAllergies state`() = runTest {
        val reading =
            PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val dailyData = listOf(
            DailyPollen(date = "2023-05-01", readings = listOf(reading)),
            DailyPollen(date = "2023-05-02", readings = listOf(reading)),
            DailyPollen(date = "2023-05-03", readings = listOf(reading)),
            DailyPollen(date = "2023-05-04", readings = listOf(reading))
        )
        fakeRepository.result = DataResult.Success(dailyData)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            val noAllergies = awaitItem() as ForecastUiState.NoAllergies
            assertEquals("", noAllergies.name)
            assertEquals(R.string.greeting_morning, noAllergies.greeting)
            assertEquals(LocalDate.of(2026, 10, 27), noAllergies.date)
        }
    }

    @Test
    fun `when repository has cached data and refresh error then emit Success with isOffline true`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val dailyData = listOf(
            DailyPollen(date = "2023-05-01", readings = listOf(reading)),
            DailyPollen(date = "2023-05-02", readings = listOf(reading)),
            DailyPollen(date = "2023-05-03", readings = listOf(reading)),
            DailyPollen(date = "2023-05-04", readings = listOf(reading))
        )
        fakeRepository.days.value = dailyData
        fakeRepository.refreshResult = DataResult.Error(DataError.NO_CONNECTION)
        fakeRepository.refreshGate = CompletableDeferred()
        userPreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            val firstSuccess = awaitItem() as ForecastUiState.Success
            assertFalse(firstSuccess.isOffline)
            fakeRepository.refreshGate!!.complete(Unit)
            val secondSuccess = awaitItem() as ForecastUiState.Success
            assertTrue(secondSuccess.isOffline)
            assertEquals(4, secondSuccess.days.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `when repository returns data with fetchedAt 30 minutes ago then emit Success with savedHoursAgo 0`() = runTest {
        val reading = PollenReading(type = PollenType.GRASS, dailyMean = 15.0, level = PollenLevel.LOW)
        val dailyData = listOf(
            DailyPollen(date = "2023-05-01", readings = listOf(reading)),
            DailyPollen(date = "2023-05-02", readings = listOf(reading)),
            DailyPollen(date = "2023-05-03", readings = listOf(reading)),
            DailyPollen(date = "2023-05-04", readings = listOf(reading))
        )
        fakeRepository.days.value = dailyData
        fakeRepository.fetchedAt.value = Instant.parse("2026-10-27T07:00:00Z")
        userPreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            val success = awaitItem() as ForecastUiState.Success
            assertEquals(0L, success.savedHoursAgo)
        }
    }

    @Test
    fun `when location is out of coverage then emit OutOfCoverage state`() = runTest {
        fakeLocationRepository.location = com.aacroche.polenalert.domain.model.Coordinates(0.0, 0.0)
        userPreferencesRepository.setAllergy(PollenType.GRASS, true)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(ForecastUiState.OutOfCoverage, awaitItem())
        }
    }

    @Test
    fun `when error state and place present then error state has locationLabel`() = runTest {
        val coords = com.aacroche.polenalert.domain.model.Coordinates(37.3891, -5.9845)
        val sevilla = com.aacroche.polenalert.domain.model.Place(name = "Sevilla", region = "Andalucía", country = "España", coordinates = coords)
        userPreferencesRepository.setManualPlace(sevilla)
        userPreferencesRepository.setAllergy(PollenType.GRASS, true)
        fakeRepository.days.value = emptyList()
        fakeRepository.refreshResult = DataResult.Error(DataError.NO_CONNECTION)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            val errorState = awaitItem() as ForecastUiState.Error
            assertEquals("Sevilla · Andalucía", errorState.locationLabel)
        }
    }

    @Test
    fun `when no allergies state and place present then no allergies state has locationLabel`() = runTest {
        val coords = com.aacroche.polenalert.domain.model.Coordinates(37.3891, -5.9845)
        val sevilla = com.aacroche.polenalert.domain.model.Place(name = "Sevilla", region = "Andalucía", country = "España", coordinates = coords)
        userPreferencesRepository.setManualPlace(sevilla)

        val viewModel = ForecastViewModel(getMyPollen, clock)

        viewModel.uiState.test {
            assertEquals(ForecastUiState.Loading, awaitItem())
            advanceUntilIdle()
            val noAllergiesState = awaitItem() as ForecastUiState.NoAllergies
            assertEquals("Sevilla · Andalucía", noAllergiesState.locationLabel)
        }
    }
}
