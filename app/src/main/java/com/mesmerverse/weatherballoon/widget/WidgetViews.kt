package com.mesmerverse.weatherballoon.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.mesmerverse.weatherballoon.MainActivity
import com.mesmerverse.weatherballoon.R
import com.mesmerverse.weatherballoon.data.CachedForecast
import com.mesmerverse.weatherballoon.ui.clockLabel
import com.mesmerverse.weatherballoon.ui.displayTemp
import com.mesmerverse.weatherballoon.ui.displayWind
import com.mesmerverse.weatherballoon.ui.sky
import com.mesmerverse.weatherballoon.ui.theme.SkyPalette
import com.mesmerverse.weatherballoon.ui.theme.skyPalette
import com.mesmerverse.weatherballoon.ui.windDirection
import com.mesmerverse.weatherballoon.ui.wmoEmoji
import com.mesmerverse.weatherballoon.ui.wmoLabel
import java.util.concurrent.ConcurrentHashMap

// A vertical gradient is uniform horizontally: a narrow bitmap stretched by
// the ImageView keeps the app's exact top and bottom colours at any size.
private const val GRADIENT_WIDTH = 16
private const val GRADIENT_HEIGHT = 512

/** The widget's text, colours and icon come from the same functions as the app's hero. */
internal fun widgetViews(
    context: Context,
    cached: CachedForecast?,
    fahrenheit: Boolean,
): RemoteViews {
    val current = cached?.forecast?.current
    val palette = skyPalette(current?.let { sky(it.code) }, current?.isDay ?: true)
    val views = RemoteViews(context.packageName, R.layout.weather_widget_wide)

    views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
    views.setTextColor(R.id.widget_temperature, palette.ink.toArgb())
    views.setTextColor(R.id.widget_condition, palette.ink.toArgb())
    views.setTextColor(R.id.widget_details, palette.dim.toArgb())
    views.setTextColor(R.id.widget_wind, palette.dim.toArgb())
    views.setTextColor(R.id.widget_sun, palette.dim.toArgb())

    if (cached == null || current == null) {
        // No bitmap for the empty state: a flat sky tone and no blank rows.
        views.setInt(R.id.widget_background, "setBackgroundColor", palette.top.toArgb())
        views.setTextViewText(R.id.widget_icon, "")
        views.setTextViewText(R.id.widget_temperature, "—")
        views.setViewVisibility(R.id.widget_condition, View.GONE)
        views.setViewVisibility(R.id.widget_details, View.GONE)
        views.setViewVisibility(R.id.widget_wind, View.GONE)
        views.setViewVisibility(R.id.widget_sun, View.GONE)
        return views
    }
    views.setImageViewBitmap(R.id.widget_background, skyBitmap(palette))

    val is24h = DateFormat.is24HourFormat(context)
    val today = cached.forecast.daily.firstOrNull()
    val temperature = "${displayTemp(current.tempC, fahrenheit)}°"
    val details = "Feels ${displayTemp(current.apparentC, fahrenheit)}°  ·  ${current.humidity}%"
    val wind = buildString {
        append(displayWind(current.windKmh, fahrenheit))
        current.windDirectionDeg?.let { append(" ${windDirection(it)}") }
    }
    val sun = today?.let {
        "↑ ${clockLabel(it.sunrise, is24h)}   ↓ ${clockLabel(it.sunset, is24h)}"
    }.orEmpty()

    views.setTextViewText(R.id.widget_icon, wmoEmoji(current.code, current.isDay))
    views.setTextViewText(R.id.widget_temperature, temperature)
    views.setTextViewText(R.id.widget_condition, wmoLabel(current.code))
    views.setTextViewText(R.id.widget_details, details)
    views.setTextViewText(R.id.widget_wind, wind)
    views.setTextViewText(R.id.widget_sun, sun)
    return views
}

// Nine palettes at most; keeping their bitmaps avoids rebuilding the same
// 32 KB gradient for every widget and every refresh.
private val gradientCache = ConcurrentHashMap<Pair<Int, Int>, Bitmap>()

private fun skyBitmap(palette: SkyPalette): Bitmap {
    val top = palette.top.toArgb()
    val bottom = palette.bottom.toArgb()
    return gradientCache.getOrPut(top to bottom) {
        val bitmap = Bitmap.createBitmap(GRADIENT_WIDTH, GRADIENT_HEIGHT, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, GRADIENT_HEIGHT.toFloat(),
                top, bottom, Shader.TileMode.CLAMP,
            )
        }
        Canvas(bitmap).drawRect(0f, 0f, GRADIENT_WIDTH.toFloat(), GRADIENT_HEIGHT.toFloat(), paint)
        bitmap
    }
}

private fun openAppIntent(context: Context): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
        context,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
