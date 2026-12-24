package com.fajr.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fajr.app.data.Place
import com.fajr.app.data.Settings
import com.fajr.app.data.SettingsStore
import com.fajr.app.location.LocationProvider
import com.fajr.app.log.PrayerLog
import com.fajr.app.log.PrayerStatus
import com.fajr.app.prayer.DawnPhaseResolver
import com.fajr.app.prayer.DawnSnapshot
import com.fajr.app.prayer.Phase
import com.fajr.app.reminder.DawnScreen
import com.fajr.app.reminder.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DawnUiState(
    val settings: Settings,
    val snapshot: DawnSnapshot?,
    val zone: ZoneId,
    val today: LocalDate,
    val log: Map<LocalDate, PrayerStatus>,
) {
    /** The most recent morning whose Fajr has entered: before Fajr, that is still yesterday. */
    val latestFajr: LocalDate get() = if (snapshot?.phase == Phase.BEFORE_FAJR) today.minusDays(1) else today
}

class DawnViewModel(app: Application) : AndroidViewModel(app) {

    private val store = SettingsStore.get(app)
    private val log = PrayerLog.get(app)
    private val locations = LocationProvider(app)

    /** Ticks once a second, aligned to the wall-clock second so the countdown never skips. */
    private val clock = flow {
        while (true) {
            val now = Instant.now()
            emit(now)
            delay(1000 - (now.toEpochMilli() % 1000) + 5)
        }
    }

    val state: StateFlow<DawnUiState> = combine(store.settings, log.entries, clock) { settings, entries, now ->
        val zone = ZoneId.systemDefault()
        DawnUiState(
            settings = settings,
            snapshot = DawnPhaseResolver.resolve(now, zone) { settings.dawnTimes(it) },
            zone = zone,
            today = now.atZone(zone).toLocalDate(),
            log = entries,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        DawnUiState(store.current, null, ZoneId.systemDefault(), LocalDate.now(), log.entries.value),
    )

    private val _locating = MutableStateFlow(false)
    val locating: StateFlow<Boolean> = _locating.asStateFlow()

    private val _locationFailed = MutableStateFlow(false)
    val locationFailed: StateFlow<Boolean> = _locationFailed.asStateFlow()

    /** Call only once location permission is granted. */
    fun locate() {
        if (_locating.value) return
        viewModelScope.launch {
            _locating.value = true
            _locationFailed.value = false
            val place = runCatching { locations.currentPlace() }.getOrNull()
            if (place != null) setPlace(place) else _locationFailed.value = true
            _locating.value = false
        }
    }

    fun setManualPlace(lat: Double, lng: Double) {
        viewModelScope.launch {
            setPlace(Place(lat, lng, null))
            val name = runCatching { locations.placeName(lat, lng) }.getOrNull()
            if (name != null) setPlace(Place(lat, lng, name))
        }
    }

    private fun setPlace(place: Place) = update { it.copy(place = place) }

    fun answer(day: LocalDate, status: PrayerStatus?) {
        log.set(day, status)
        // Once today is answered, the dawn banner has nothing left to say.
        if (status != null && day == LocalDate.now()) DawnScreen.dismiss(getApplication())
    }

    fun update(transform: (Settings) -> Settings) {
        store.update(transform)
        ReminderScheduler.rescheduleAll(getApplication())
    }
}
