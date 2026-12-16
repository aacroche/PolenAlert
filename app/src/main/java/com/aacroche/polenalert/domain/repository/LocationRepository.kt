package com.aacroche.polenalert.domain.repository

import com.aacroche.polenalert.domain.model.Coordinates
import com.aacroche.polenalert.domain.model.Place

interface LocationRepository {
    fun hasLocationPermission(): Boolean
    suspend fun getCurrentLocation(): Coordinates?
    suspend fun getPlaceName(coordinates: Coordinates): Place?
}