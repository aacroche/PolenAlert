package com.aacroche.polenalert.domain.model

enum class PollenLevel {
    NONE, LOW, MEDIUM, HIGH
}

fun PollenLevel.reaches(threshold: PollenLevel): Boolean =
    (this != PollenLevel.NONE) && (ordinal >= threshold.ordinal)
