package com.aacroche.polenalert.ui.profile

import app.cash.turbine.test
import com.aacroche.polenalert.domain.model.Coordinates
import com.aacroche.polenalert.domain.model.Place
import com.aacroche.polenalert.domain.model.PollenType
import com.aacroche.polenalert.domain.model.UserPreferences
import com.aacroche.polenalert.utils.FakeUserPreferencesRepository
import com.aacroche.polenalert.utils.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

import com.aacroche.polenalert.domain.model.PollenLevel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakeRepository: FakeUserPreferencesRepository
    private lateinit var viewModel: ProfileViewModel

    @Before
    fun setUp() {
        fakeRepository = FakeUserPreferencesRepository()
        viewModel = ProfileViewModel(fakeRepository)
    }

    @Test
    fun `initial state emits default user preferences`() = runTest {
        viewModel.uiState.test {
            assertEquals(UserPreferences(), awaitItem())
        }
    }

    @Test
    fun `onNameSaved calls repository setName and updates state`() = runTest {
        viewModel.uiState.test {
            assertEquals(UserPreferences(), awaitItem())

            viewModel.onNameSaved("Alice")
            advanceUntilIdle()

            assertEquals("Alice", fakeRepository.lastSavedName)
            assertEquals(UserPreferences(name = "Alice"), awaitItem())
        }
    }

    @Test
    fun `onAllergyToggled enables and disables allergy correctly`() = runTest {
        viewModel.uiState.test {
            assertEquals(UserPreferences(), awaitItem())

            viewModel.onAllergyToggled(PollenType.GRASS, true)
            advanceUntilIdle()
            assertEquals(setOf(PollenType.GRASS), awaitItem().allergies)

            viewModel.onAllergyToggled(PollenType.GRASS, false)
            advanceUntilIdle()
            assertEquals(emptySet<PollenType>(), awaitItem().allergies)
        }
    }

    @Test
    fun `onUseCurrentLocation sets manualPlace to null`() = runTest {
        val coords = Coordinates(37.3891, -5.9845)
        val place = Place(name = "Sevilla", region = "Andalucía", country = "España", coordinates = coords)

        viewModel.uiState.test {
            assertEquals(null, awaitItem().manualPlace)

            fakeRepository.setManualPlace(place)
            assertEquals(place, awaitItem().manualPlace)

            viewModel.onUseCurrentLocation()
            assertEquals(null, awaitItem().manualPlace)
        }
    }

    @Test
    fun `onAllertsEnabled toggles alert switch in fake repository and state`() = runTest {
        viewModel.uiState.test {
            assertFalse(awaitItem().alertsEnabled)

            viewModel.onAllertsEnabled(true)
            advanceUntilIdle()

            assertTrue(awaitItem().alertsEnabled)
        }
    }

    @Test
    fun `onAlertLevelChanged updates alertLevel in fake repository and state`() = runTest {
        viewModel.uiState.test {
            assertEquals(PollenLevel.HIGH, awaitItem().alertLevel)

            viewModel.onAlertLevelChanged(PollenLevel.MEDIUM)
            advanceUntilIdle()

            assertEquals(PollenLevel.MEDIUM, awaitItem().alertLevel)
        }
    }
}

