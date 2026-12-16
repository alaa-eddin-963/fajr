package com.fajr.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.fajr.app.reminder.ReminderReceiver
import com.fajr.app.reminder.ReminderScheduler
import com.fajr.app.ui.DawnViewModel
import com.fajr.app.ui.screens.MainScreen
import com.fajr.app.ui.screens.ManualLocationDialog
import com.fajr.app.ui.screens.SettingsScreen
import com.fajr.app.ui.theme.FajrTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DawnViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderReceiver.ensureChannel(this)
        ReminderScheduler.rescheduleAll(this)

        setContent {
            FajrTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val locating by viewModel.locating.collectAsStateWithLifecycle()
                val locationFailed by viewModel.locationFailed.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }
                var showManual by rememberSaveable { mutableStateOf(false) }
                var exactAllowed by rememberSaveable { mutableStateOf(ReminderScheduler.canScheduleExact(this)) }

                // Re-check permissions when coming back from system settings.
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    val now = ReminderScheduler.canScheduleExact(this@MainActivity)
                    if (now != exactAllowed) {
                        exactAllowed = now
                        ReminderScheduler.rescheduleAll(this@MainActivity)
                    }
                }

                val notificationPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }

                val locationPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { result ->
                    if (result.values.any { it }) viewModel.locate() else showManual = true
                    askForNotificationsOnce(notificationPermission::launch)
                }

                val useLocation = {
                    if (hasLocationPermission()) viewModel.locate()
                    else locationPermission.launch(
                        arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                    )
                }

                BackHandler(enabled = showSettings) { showSettings = false }

                AnimatedContent(
                    targetState = showSettings,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "screen",
                ) { settingsOpen ->
                    if (settingsOpen) {
                        SettingsScreen(
                            settings = state.settings,
                            exactAlarmsAllowed = exactAllowed,
                            locating = locating,
                            onBack = { showSettings = false },
                            onChange = viewModel::update,
                            onUpdateLocation = useLocation,
                            onEnterManually = { showManual = true },
                            onAllowExactAlarms = ::openExactAlarmSettings,
                        )
                    } else {
                        MainScreen(
                            state = state,
                            locating = locating,
                            locationFailed = locationFailed,
                            onUseLocation = useLocation,
                            onEnterManually = { showManual = true },
                            onOpenSettings = { showSettings = true },
                        )
                    }
                }

                if (showManual) {
                    ManualLocationDialog(
                        onDismiss = { showManual = false },
                        onConfirm = { lat, lng ->
                            showManual = false
                            viewModel.setManualPlace(lat, lng)
                            askForNotificationsOnce(notificationPermission::launch)
                        },
                    )
                }
            }
        }
    }

    private fun hasLocationPermission(): Boolean =
        listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION).any {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

    /** Reminders are the point of the app, so ask for notifications right after setup, once. */
    private fun askForNotificationsOnce(launch: (String) -> Unit) {
        if (Build.VERSION.SDK_INT < 33) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        val prefs = getSharedPreferences("fajr_flags", MODE_PRIVATE)
        if (prefs.getBoolean("asked_notifications", false)) return
        prefs.edit().putBoolean("asked_notifications", true).apply()
        launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= 31) {
            startActivity(
                Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
            )
        }
    }
}
