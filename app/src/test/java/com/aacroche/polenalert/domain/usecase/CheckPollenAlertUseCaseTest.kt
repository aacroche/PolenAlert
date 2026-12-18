package com.aacroche.polenalert.domain.usecase

import com.aacroche.polenalert.domain.model.Coordinates
import com.aacroche.polenalert.domain.model.DailyPollen
import com.aacroche.polenalert.domain.model.DataError
import com.aacroche.polenalert.domain.model.DataResult
import com.aacroche.polenalert.domain.model.Place
import com.aacroche.polenalert.domain.model.PollenLevel
import com.aacroche.polenalert.domain.model.PollenReading
import com.aacroche.polenalert.domain.model.PollenType
import com.aacroche.polenalert.domain.model.UserPreferences
import com.aacroche.polenalert.utils.FakePollenNotifier
import com.aacroche.polenalert.utils.FakePollenRepository
import com.aacroche.polenalert.utils.FakeUserPreferencesRepository
import com.aacroche.polenalert.utils.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class CheckPollenAlertUseCaseTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var pollenRepository: FakePollenRepository
    private lateinit var preferencesRepository: FakeUserPreferencesRepository
    private lateinit var notifier: FakePollenNotifier
    private lateinit var checkPollenAlertUseCase: CheckPollenAlertUseCase

    private val fixedClock = Clock.fixed(
        Instant.parse("2026-10-27T10:00:00Z"),
        ZoneId.of("UTC")
    )
    private val today = LocalDate.parse("2026-10-27")
    private val yesterday = LocalDate.parse("2026-10-26")

    @Before
    fun setUp() {
        pollenRepository = FakePollenRepository()
        preferencesRepository = FakeUserPreferencesRepository()
        notifier = FakePollenNotifier()
        checkPollenAlertUseCase = CheckPollenAlertUseCase(
            preferencesRepository,
            pollenRepository,
            notifier,
            fixedClock
        )
    }

    @Test
    fun `Avisos apagados - alertsEnabled false returns Disabled and lastAlert null`() = runTest {
        preferencesRepository.setPreferences(
            UserPreferences(
                alertsEnabled = false,
                allergies = setOf(PollenType.OLIVE),
                alertLevel = PollenLevel.HIGH
            )
        )

        val result = checkPollenAlertUseCase()

        assertEquals(AlertCheckResult.Disabled, result)
        assertNull(notifier.lastAlert)
    }

    @Test
    fun `Ya aviso hoy - lastAlertDate equals today returns AlreadyNotified without refreshing`() = runTest {
        preferencesRepository.setPreferences(
            UserPreferences(
                alertsEnabled = true,
                allergies = setOf(PollenType.OLIVE),
                alertLevel = PollenLevel.HIGH,
                lastAlertDate = today
            )
        )

        val result = checkPollenAlertUseCase()

        assertEquals(AlertCheckResult.AlreadyNotified, result)
        assertEquals(0, pollenRepository.calls)
    }

    @Test
    fun `Sin ubicacion - no manual place and no cached coordinates returns NoLocation`() = runTest {
        preferencesRepository.setPreferences(
            UserPreferences(
                alertsEnabled = true,
                allergies = setOf(PollenType.OLIVE),
                alertLevel = PollenLevel.HIGH,
                manualPlace = null
            )
        )
        pollenRepository.cachedCoordinates = null

        val result = checkPollenAlertUseCase()

        assertEquals(AlertCheckResult.NoLocation, result)
    }

    @Test
    fun `Falla la red - refresh error returns Failed and does not update lastAlertDate`() = runTest {
        preferencesRepository.setPreferences(
            UserPreferences(
                alertsEnabled = true,
                allergies = setOf(PollenType.OLIVE),
                alertLevel = PollenLevel.HIGH,
                manualPlace = Place("Madrid", null, null, Coordinates(40.4, -3.7))
            )
        )
        pollenRepository.refreshResult = DataResult.Error(DataError.NO_CONNECTION)

        val result = checkPollenAlertUseCase()

        assertEquals(AlertCheckResult.Failed, result)
        assertNull(preferencesRepository.preferences.first().lastAlertDate)
    }

    @Test
    fun `Por debajo del umbral - olive MEDIUM with alertLevel HIGH returns NothingToReport`() = runTest {
        preferencesRepository.setPreferences(
            UserPreferences(
                alertsEnabled = true,
                allergies = setOf(PollenType.OLIVE),
                alertLevel = PollenLevel.HIGH,
                manualPlace = Place("Madrid", null, null, Coordinates(40.4, -3.7))
            )
        )
        pollenRepository.refreshResult = DataResult.Success(Unit)
        pollenRepository.days.value = listOf(
            DailyPollen(
                date = "2026-10-27",
                readings = listOf(PollenReading(PollenType.OLIVE, PollenLevel.MEDIUM, 50.0))
            )
        )

        val result = checkPollenAlertUseCase()

        assertEquals(AlertCheckResult.NothingToReport, result)
        assertNull(notifier.lastAlert)
    }

    @Test
    fun `Polen que no te afecta - olive HIGH but allergies only grass returns NothingToReport`() = runTest {
        preferencesRepository.setPreferences(
            UserPreferences(
                alertsEnabled = true,
                allergies = setOf(PollenType.GRASS),
                alertLevel = PollenLevel.HIGH,
                manualPlace = Place("Madrid", null, null, Coordinates(40.4, -3.7))
            )
        )
        pollenRepository.refreshResult = DataResult.Success(Unit)
        pollenRepository.days.value = listOf(
            DailyPollen(
                date = "2026-10-27",
                readings = listOf(
                    PollenReading(PollenType.OLIVE, PollenLevel.HIGH, 200.0),
                    PollenReading(PollenType.GRASS, PollenLevel.LOW, 10.0)
                )
            )
        )

        val result = checkPollenAlertUseCase()

        assertEquals(AlertCheckResult.NothingToReport, result)
        assertNull(notifier.lastAlert)
    }

    @Test
    fun `Hay que avisar - olive HIGH plus grass MEDIUM with level MEDIUM returns Notified and sets lastAlertDate`() = runTest {
        preferencesRepository.setPreferences(
            UserPreferences(
                alertsEnabled = true,
                allergies = setOf(PollenType.OLIVE, PollenType.GRASS),
                alertLevel = PollenLevel.MEDIUM,
                manualPlace = Place("Madrid", null, null, Coordinates(40.4, -3.7))
            )
        )
        pollenRepository.refreshResult = DataResult.Success(Unit)
        pollenRepository.days.value = listOf(
            DailyPollen(
                date = "2026-10-27",
                readings = listOf(
                    PollenReading(PollenType.GRASS, PollenLevel.MEDIUM, 40.0),
                    PollenReading(PollenType.OLIVE, PollenLevel.HIGH, 150.0)
                )
            )
        )

        val result = checkPollenAlertUseCase()

        assertEquals(AlertCheckResult.Notified, result)
        assertEquals(today, preferencesRepository.preferences.first().lastAlertDate)
        assertNotNull(notifier.lastAlert)
        assertEquals(2, notifier.lastAlert!!.readings.size)
        assertEquals(PollenType.OLIVE, notifier.lastAlert!!.readings[0].type)
        assertEquals(PollenType.GRASS, notifier.lastAlert!!.readings[1].type)
        assertEquals("Madrid", notifier.lastAlert!!.placeName)
    }

    @Test
    fun `Ayer aviso - lastAlertDate equals yesterday notifies again`() = runTest {
        preferencesRepository.setPreferences(
            UserPreferences(
                alertsEnabled = true,
                allergies = setOf(PollenType.OLIVE),
                alertLevel = PollenLevel.HIGH,
                manualPlace = Place("Madrid", null, null, Coordinates(40.4, -3.7)),
                lastAlertDate = yesterday
            )
        )
        pollenRepository.refreshResult = DataResult.Success(Unit)
        pollenRepository.days.value = listOf(
            DailyPollen(
                date = "2026-10-27",
                readings = listOf(PollenReading(PollenType.OLIVE, PollenLevel.HIGH, 150.0))
            )
        )

        val result = checkPollenAlertUseCase()

        assertEquals(AlertCheckResult.Notified, result)
        assertEquals(today, preferencesRepository.preferences.first().lastAlertDate)
        assertNotNull(notifier.lastAlert)
    }
}
