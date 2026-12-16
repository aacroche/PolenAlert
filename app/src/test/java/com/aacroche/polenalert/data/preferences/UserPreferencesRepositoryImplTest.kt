package com.aacroche.polenalert.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.aacroche.polenalert.domain.model.PollenLevel
import com.aacroche.polenalert.utils.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class UserPreferencesRepositoryImplTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `when preferences are empty then alertsEnabled is false and alertLevel is HIGH`() = runTest {
        val testDispatcher = UnconfinedTestDispatcher()
        val testScope = TestScope(testDispatcher)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { tempFolder.newFile("test_user_preferences_empty.preferences_pb") }
        )
        val repository = UserPreferencesRepositoryImpl(dataStore)
        val prefs = repository.preferences.first()

        assertFalse(prefs.alertsEnabled)
        assertEquals(PollenLevel.HIGH, prefs.alertLevel)
    }

    @Test
    fun `when alertLevel has unknown saved value VERY_HIGH then alertLevel is HIGH without exception`() = runTest {
        val testDispatcher = UnconfinedTestDispatcher()
        val testScope = TestScope(testDispatcher)
        val file = tempFolder.newFile("test_unknown_level.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { file }
        )
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("alert_level")] = "VERY_HIGH"
        }

        val repository = UserPreferencesRepositoryImpl(dataStore)
        val prefs = repository.preferences.first()

        assertEquals(PollenLevel.HIGH, prefs.alertLevel)
    }
}
