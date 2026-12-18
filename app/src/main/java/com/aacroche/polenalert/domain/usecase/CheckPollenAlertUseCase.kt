package com.aacroche.polenalert.domain.usecase

import com.aacroche.polenalert.domain.model.DataResult
import com.aacroche.polenalert.domain.model.PollenAlert
import com.aacroche.polenalert.domain.model.PollenNotifier
import com.aacroche.polenalert.domain.model.reaches
import com.aacroche.polenalert.domain.repository.PollenRepository
import com.aacroche.polenalert.domain.repository.UserPreferencesRepository
import jakarta.inject.Inject
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate


sealed interface AlertCheckResult {
    data object Disabled : AlertCheckResult
    data object AlreadyNotified : AlertCheckResult
    data object NoLocation : AlertCheckResult
    data object Failed : AlertCheckResult
    data object NothingToReport : AlertCheckResult
    data object Notified : AlertCheckResult
}

class CheckPollenAlertUseCase @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val pollenRepository: PollenRepository,
    private val notifier: PollenNotifier,
    private val clock: Clock,
) {
    suspend operator fun invoke(): AlertCheckResult {
        val prefs = preferencesRepository.preferences.first()
        if (!prefs.alertsEnabled || prefs.allergies.isEmpty()) return AlertCheckResult.Disabled

        val today = LocalDate.now(clock)
        if (prefs.lastAlertDate == today) return AlertCheckResult.AlreadyNotified

        val coordinates = prefs.manualPlace?.coordinates
            ?: pollenRepository.lastCachedCoordinates()
            ?: return AlertCheckResult.NoLocation

        if (pollenRepository.refresh(coordinates) is DataResult.Error) return AlertCheckResult.Failed

        val todayReadings = pollenRepository.observeDailyPollen(coordinates).first()
            .days.firstOrNull { LocalDate.parse(it.date) == today }
            ?.readings.orEmpty()
            .filter { it.type in prefs.allergies && it.level.reaches(prefs.alertLevel) }
            .sortedByDescending { it.level.ordinal }

        if (todayReadings.isEmpty()) return AlertCheckResult.NothingToReport

        notifier.showPollenAlert(
            PollenAlert(
                placeName = prefs.manualPlace?.name,
                readings = todayReadings
            )
        )
        preferencesRepository.setLastAlertDate(today)
        return AlertCheckResult.Notified
    }
}