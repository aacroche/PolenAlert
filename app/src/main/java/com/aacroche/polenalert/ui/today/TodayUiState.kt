package com.aacroche.polenalert.ui.today

import androidx.annotation.StringRes
import com.aacroche.polenalert.domain.model.DailyPollen
import com.aacroche.polenalert.domain.model.DataError
import com.aacroche.polenalert.domain.model.PollenReading
import java.time.LocalDate
import java.time.LocalDateTime

sealed interface TodayUiState {
    data object Loading : TodayUiState
    data class Success(
        val today: DailyPollen,
        val nextDays: List<DailyPollen>,
        val date: LocalDate,
        @StringRes val greeting: Int,
        val dominant: PollenReading,
        val name: String,
        val locationLabel: String?,
        val hasLocation: Boolean,
        val isOffline: Boolean,
        val savedAt: LocalDateTime?,
        val savedHoursAgo: Long?,
        val isRefreshing: Boolean,
    ) : TodayUiState

    data class OutOfSeason(val locationLabel: String?) : TodayUiState
    data object OutOfCoverage : TodayUiState
    data object LocationUnavailable : TodayUiState
    data class NoLocation(
        val date: LocalDate,
        @StringRes val greeting: Int,
        val name: String
    ) : TodayUiState

    data class Error(val error: DataError, val locationLabel: String? = null) : TodayUiState
    data class NoAllergies(
        val date: LocalDate,
        @StringRes val greeting: Int,
        val name: String,
        val locationLabel: String?
    ) :
        TodayUiState
}