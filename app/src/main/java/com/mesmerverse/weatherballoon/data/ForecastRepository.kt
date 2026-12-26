package com.mesmerverse.weatherballoon.data

import kotlinx.coroutines.flow.first

class ForecastRepository(
    private val store: WeatherStore,
    private val locations: LocationRepository,
) {

    sealed interface PlaceResolution {
        data class Resolved(val place: Place) : PlaceResolution
        data object NeedsPermission : PlaceResolution
        data object Unavailable : PlaceResolution
    }

    data class SavedForecast(
        val result: OpenMeteo.FetchResult,
        val fetchedAt: Long,
    )

    suspend fun resolvePlace(): PlaceResolution {
        store.settings.first().pinnedPlace?.let { return PlaceResolution.Resolved(it) }
        if (!locations.hasPermission()) return PlaceResolution.NeedsPermission
        val (rawLat, rawLon) = locations.currentLocation() ?: return PlaceResolution.Unavailable
        // Round to ~1 km before the geocoder or any other request leaves the device.
        val lat = roundCoordinate(rawLat)
        val lon = roundCoordinate(rawLon)
        val place = Place(locations.placeName(lat, lon) ?: "My location", lat, lon)
        return PlaceResolution.Resolved(place)
    }

    suspend fun fetchAndSave(place: Place, server: String?): SavedForecast {
        val fetch = OpenMeteo.fetchForecast(
            place.lat,
            place.lon,
            server ?: OpenMeteo.PUBLIC_FORECAST_SERVER,
        )
        val now = System.currentTimeMillis()
        runCatching { store.saveCache(fetch.rawJson, place.label, now) }
        return SavedForecast(fetch, now)
    }

    private fun roundCoordinate(value: Double): Double = Math.round(value * 100) / 100.0
}
