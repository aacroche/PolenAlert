package com.aacroche.polenalert.domain.model

interface PollenNotifier {
    fun showPollenAlert(alert: PollenAlert)
}