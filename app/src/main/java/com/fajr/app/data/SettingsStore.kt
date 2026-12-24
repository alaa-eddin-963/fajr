package com.fajr.app.data

import android.content.Context
import android.content.SharedPreferences
import com.fajr.app.prayer.CalculationMethod
import com.fajr.app.prayer.DawnCalculator
import com.fajr.app.prayer.DawnTimes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

data class Place(val latitude: Double, val longitude: Double, val name: String?)

data class Settings(
    val place: Place? = null,
    val method: CalculationMethod = CalculationMethod.DEFAULT,
    val fajrOffsetMinutes: Int = 0,
    val fajrReminder: Boolean = true,
    val bedtimeReminder: Boolean = true,
    /** Minutes after midnight. */
    val bedtimeMinutes: Int = 22 * 60,
    val bedtimeSound: Boolean = true,
) {
    fun dawnTimes(date: LocalDate): DawnTimes? {
        val p = place ?: return null
        return DawnCalculator.compute(date, p.latitude, p.longitude, method, fajrOffsetMinutes)
    }
}

/** App settings in SharedPreferences, exposed as a flow so the UI and the reminders stay in step. */
class SettingsStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("fajr_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    val current: Settings get() = _settings.value

    fun update(transform: (Settings) -> Settings) {
        val next = transform(_settings.value)
        write(next)
        _settings.value = next
    }

    private fun read(): Settings {
        val hasPlace = prefs.contains(KEY_LAT) && prefs.contains(KEY_LNG)
        return Settings(
            place = if (hasPlace) Place(
                latitude = Double.fromBits(prefs.getLong(KEY_LAT, 0)),
                longitude = Double.fromBits(prefs.getLong(KEY_LNG, 0)),
                name = prefs.getString(KEY_PLACE_NAME, null),
            ) else null,
            method = CalculationMethod.fromName(prefs.getString(KEY_METHOD, null)),
            fajrOffsetMinutes = prefs.getInt(KEY_OFFSET, 0),
            fajrReminder = prefs.getBoolean(KEY_FAJR_REMINDER, true),
            bedtimeReminder = prefs.getBoolean(KEY_BEDTIME_REMINDER, true),
            bedtimeMinutes = prefs.getInt(KEY_BEDTIME_MINUTES, 22 * 60),
            bedtimeSound = prefs.getBoolean(KEY_BEDTIME_SOUND, true),
        )
    }

    private fun write(s: Settings) {
        prefs.edit().apply {
            if (s.place != null) {
                putLong(KEY_LAT, s.place.latitude.toRawBits())
                putLong(KEY_LNG, s.place.longitude.toRawBits())
                putString(KEY_PLACE_NAME, s.place.name)
            } else {
                remove(KEY_LAT); remove(KEY_LNG); remove(KEY_PLACE_NAME)
            }
            putString(KEY_METHOD, s.method.name)
            putInt(KEY_OFFSET, s.fajrOffsetMinutes)
            putBoolean(KEY_FAJR_REMINDER, s.fajrReminder)
            putBoolean(KEY_BEDTIME_REMINDER, s.bedtimeReminder)
            putInt(KEY_BEDTIME_MINUTES, s.bedtimeMinutes)
            putBoolean(KEY_BEDTIME_SOUND, s.bedtimeSound)
        }.apply()
    }

    companion object {
        private const val KEY_LAT = "lat"
        private const val KEY_LNG = "lng"
        private const val KEY_PLACE_NAME = "place_name"
        private const val KEY_METHOD = "method"
        private const val KEY_OFFSET = "fajr_offset"
        private const val KEY_FAJR_REMINDER = "fajr_reminder"
        private const val KEY_BEDTIME_REMINDER = "bedtime_reminder"
        private const val KEY_BEDTIME_MINUTES = "bedtime_minutes"
        private const val KEY_BEDTIME_SOUND = "bedtime_sound"

        @Volatile private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore =
            instance ?: synchronized(this) {
                instance ?: SettingsStore(context).also { instance = it }
            }
    }
}
