package com.aacroche.polenalert.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aacroche.polenalert.domain.AlertScheduler
import com.aacroche.polenalert.domain.model.PollenAlert
import com.aacroche.polenalert.domain.model.PollenLevel
import com.aacroche.polenalert.domain.model.PollenNotifier
import com.aacroche.polenalert.domain.model.PollenReading
import com.aacroche.polenalert.domain.model.PollenType
import com.aacroche.polenalert.domain.model.UserPreferences
import com.aacroche.polenalert.domain.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: UserPreferencesRepository,
    private val notifier: PollenNotifier,
    private val scheduler: AlertScheduler,
) : ViewModel() {

    val uiState: StateFlow<UserPreferences> = repository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferences()
        )

    fun onNameSaved(name: String) {
        viewModelScope.launch { repository.setName(name) }
    }

    fun onAllergyToggled(type: PollenType, enabled: Boolean) {
        viewModelScope.launch { repository.setAllergy(type, enabled) }
    }

    fun onUseCurrentLocation() {
        viewModelScope.launch { repository.setManualPlace(null) }
    }

    fun onAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAlertsEnabled(enabled)
            if (enabled) scheduler.schedule() else scheduler.cancel()
        }
    }

    fun onAlertLevelChanged(level: PollenLevel) {
        viewModelScope.launch { repository.setAlertLevel(level) }
    }

    fun onTestAlert() {
        notifier.showPollenAlert(
            PollenAlert(
                placeName = "Sevilla",
                readings = listOf(
                    PollenReading(PollenType.OLIVE, PollenLevel.HIGH, 220.0),
                    PollenReading(PollenType.GRASS, PollenLevel.MEDIUM, 34.0),
                ),
            )
        )
    }

    fun runNow() {
        scheduler.runNow()
    }

}