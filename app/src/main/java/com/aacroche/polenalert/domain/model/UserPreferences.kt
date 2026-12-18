package com.aacroche.polenalert.domain.model

import java.time.LocalDate

data class UserPreferences(
    val name: String="",
    val allergies: Set<PollenType> = emptySet(),
    val manualPlace: Place? = null,
    val alertsEnabled: Boolean = false,
    val alertLevel: PollenLevel = PollenLevel.HIGH,
    val lastAlertDate: LocalDate? = null,
)
