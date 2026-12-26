package com.mesmerverse.weatherballoon.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.mesmerverse.weatherballoon.data.ForecastRepository
import com.mesmerverse.weatherballoon.data.LocationRepository
import com.mesmerverse.weatherballoon.data.WeatherStore
import com.mesmerverse.weatherballoon.ui.localeFahrenheit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val FRESH_MS = 30 * 60_000L

/** Current conditions on the app's sky gradient; 2×1. */
class WeatherWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        val ids = when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_UPDATE ->
                intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS) ?: allIds(context)

            AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED -> intArrayOf(
                intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                ),
            )

            else -> {
                super.onReceive(context, intent)
                return
            }
        }
        updateAsync(context, ids.filter { it != AppWidgetManager.INVALID_APPWIDGET_ID }.toIntArray(), refresh = true)
    }

    private fun updateAsync(context: Context, ids: IntArray, refresh: Boolean) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try {
                runCatching { renderWidgets(appContext, ids, refresh) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** Redraw every placed instance after the app saves a forecast or switches units. */
        fun updateAll(context: Context) {
            val appContext = context.applicationContext
            val ids = allIds(appContext)
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.Default).launch {
                runCatching { renderWidgets(appContext, ids, refresh = false) }
            }
        }

        private fun allIds(context: Context): IntArray =
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, WeatherWidget::class.java))
    }
}

/** What both the provider and the app's refresh path draw. */
private suspend fun renderWidgets(context: Context, ids: IntArray, refresh: Boolean) {
    val store = WeatherStore(context)
    if (refresh) refreshIfStale(context, store)
    val cached = store.cachedForecast()
    val fahrenheit = store.settings.first().fahrenheit ?: localeFahrenheit()
    val manager = AppWidgetManager.getInstance(context)
    for (id in ids) {
        manager.updateAppWidget(id, widgetViews(context, cached, fahrenheit))
    }
}

private suspend fun refreshIfStale(context: Context, store: WeatherStore) {
    val cached = store.cachedForecast()
    if (cached != null && System.currentTimeMillis() - cached.fetchedAt < FRESH_MS) return
    val forecasts = ForecastRepository(store, LocationRepository(context))
    val place = when (val resolution = forecasts.resolvePlace()) {
        is ForecastRepository.PlaceResolution.Resolved -> resolution.place
        else -> return
    }
    val server = store.settings.first().forecastServer
    runCatching { forecasts.fetchAndSave(place, server) }
}
