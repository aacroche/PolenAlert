package com.aacroche.polenalert.domain.model

data class UserPreferences(
    val name: String="",
    val allergies: Set<PollenType> = emptySet(),
    val manualPlace: Place? = null,
    val alertsEnabled: Boolean = false,
    val alertLevel: PollenLevel = PollenLevel.HIGH,
)
