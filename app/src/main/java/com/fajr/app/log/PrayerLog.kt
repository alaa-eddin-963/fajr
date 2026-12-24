package com.fajr.app.log

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * The user's own record of Fajr, one answer per date. It is private: kept in its own file so
 * that res/xml/backup_rules.xml and data_extraction_rules.xml can leave it out of cloud backup.
 */
class PrayerLog private constructor(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("fajr_prayer_log", Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(read())
    val entries: StateFlow<Map<LocalDate, PrayerStatus>> = _entries.asStateFlow()

    /** Records the answer for [day], or clears it when [status] is null. */
    fun set(day: LocalDate, status: PrayerStatus?) {
        prefs.edit().apply {
            if (status != null) putString(day.toString(), status.name) else remove(day.toString())
        }.apply()
        _entries.value = if (status != null) _entries.value + (day to status) else _entries.value - day
    }

    private fun read(): Map<LocalDate, PrayerStatus> = buildMap {
        prefs.all.forEach { (key, value) ->
            val day = runCatching { LocalDate.parse(key) }.getOrNull()
            val status = PrayerStatus.entries.find { it.name == value }
            if (day != null && status != null) put(day, status)
        }
    }

    companion object {
        @Volatile private var instance: PrayerLog? = null

        fun get(context: Context): PrayerLog =
            instance ?: synchronized(this) { instance ?: PrayerLog(context).also { instance = it } }
    }
}
