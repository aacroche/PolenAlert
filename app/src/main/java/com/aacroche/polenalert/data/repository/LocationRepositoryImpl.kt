package com.aacroche.polenalert.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.core.content.ContextCompat
import com.aacroche.polenalert.domain.model.Coordinates
import com.aacroche.polenalert.domain.model.Place
import com.aacroche.polenalert.domain.repository.LocationRepository
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

class LocationRepositoryImpl @Inject constructor(@ApplicationContext private val context: Context) :
    LocationRepository {
    override fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(): Coordinates? {
        if (!hasLocationPermission()) return null
        val client = LocationServices.getFusedLocationProviderClient(context)

        val location =
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
                ?: client.lastLocation.await()
                ?: client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
        return location?.let {
            Coordinates(it.latitude, it.longitude)
            //Log.d("PolenAlert", "coordinates= ${it.latitud} ${it.longitude}}")
        }
    }


    override suspend fun getPlaceName(coordinates: Coordinates): Place? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())

        val address: Address? = withTimeoutOrNull(GEOCODER_TIMEOUT_MS.milliseconds) {
            //We use both version because we have minSdk = 26
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(coordinates.latitude, coordinates.longitude, 1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                cont.resume(addresses.firstOrNull())
                            }
                            override fun onError(errorMessage: String?) {
                                cont.resume(null)
                            }
                        })
                }
            } else { //For Android 13 this version is deprecated
                withContext(Dispatchers.IO) {
                    try {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(coordinates.latitude, coordinates.longitude, 1)?.firstOrNull()
                    } catch (e: IOException) {
                        null
                    }
                }
            }
        }

        return address?.let {
            Place(
                name = it.locality ?: it.subAdminArea ?: return null, // For small countries locality is null
                region = it.adminArea,
                country = it.countryName,
                coordinates = coordinates,
            )
        }
    }

    private companion object { const val GEOCODER_TIMEOUT_MS = 2_000L }
}