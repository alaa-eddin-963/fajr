package com.fajr.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.fajr.app.reminder.DawnScreen
import com.fajr.app.reminder.ReminderScheduler
import com.fajr.app.ui.DawnViewModel
import com.fajr.app.ui.screens.DawnNeed
import com.fajr.app.ui.screens.MainScreen
import com.fajr.app.ui.screens.ManualLocationDialog
import com.fajr.app.ui.screens.ReportScreen
import com.fajr.app.ui.screens.SettingsScreen
import com.fajr.app.ui.theme.FajrTheme

private enum class Screen { MAIN, SETTINGS, REPORT }

class MainActivity : ComponentActivity() {

    private val viewModel: DawnViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The background is always dark, so the system bar icons must always be light.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        DawnScreen.ensureChannel(this)
        ReminderScheduler.rescheduleAll(this)

        setContent {
            FajrTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val locating by viewModel.locating.collectAsStateWithLifecycle()
                val locationFailed by viewModel.locationFailed.collectAsStateWithLifecycle()
                var screen by rememberSaveable { mutableStateOf(Screen.MAIN) }
                var showManual by rememberSaveable { mutableStateOf(false) }
                var missing by remember { mutableStateOf(missingPermissions()) }

                // Re-check permissions when coming back from system settings.
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    missing = missingPermissions()
                    ReminderScheduler.rescheduleAll(this@MainActivity)
                }

                val notificationPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { missing = missingPermissions() }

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

                BackHandler(enabled = screen != Screen.MAIN) { screen = Screen.MAIN }

                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "screen",
                ) { shown ->
                    when (shown) {
                        Screen.SETTINGS -> SettingsScreen(
                            settings = state.settings,
                            missing = missing,
                            locating = locating,
                            onBack = { screen = Screen.MAIN },
                            onChange = viewModel::update,
                            onUpdateLocation = useLocation,
                            onEnterManually = { showManual = true },
                            onAllow = ::openPermissionSettings,
                            onTest = ::testDawnScreen,
                        )
                        Screen.REPORT -> ReportScreen(
                            log = state.log,
                            latest = state.latestFajr,
                            onBack = { screen = Screen.MAIN },
                            onAnswer = viewModel::answer,
                        )
                        Screen.MAIN -> MainScreen(
                            state = state,
                            locating = locating,
                            locationFailed = locationFailed,
                            needsPermission = state.settings.fajrReminder && missing.isNotEmpty(),
                            onUseLocation = useLocation,
                            onEnterManually = { showManual = true },
                            onOpenSettings = { screen = Screen.SETTINGS },
                            onOpenReport = { screen = Screen.REPORT },
                            onAnswer = viewModel::answer,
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

    private fun missingPermissions(): List<DawnNeed> = buildList {
        if (!DawnScreen.canNotify(this@MainActivity)) add(DawnNeed.NOTIFICATIONS)
        if (!DawnScreen.canUseFullScreen(this@MainActivity)) add(DawnNeed.FULL_SCREEN)
        if (!ReminderScheduler.canScheduleExact(this@MainActivity)) add(DawnNeed.EXACT_ALARM)
    }

    private fun openPermissionSettings(need: DawnNeed) {
        val app = Uri.parse("package:$packageName")
        when {
            need == DawnNeed.NOTIFICATIONS -> startActivity(
                Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, packageName)
            )
            need == DawnNeed.FULL_SCREEN && Build.VERSION.SDK_INT >= 34 ->
                startActivity(Intent(AndroidSettings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, app))
            need == DawnNeed.EXACT_ALARM && Build.VERSION.SDK_INT >= 31 ->
                startActivity(Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app))
        }
    }

    /** Leaves a few seconds to lock the phone, since the effect only shows with the screen off. */
    private fun testDawnScreen() {
        Toast.makeText(this, R.string.test_hint, Toast.LENGTH_LONG).show()
        val context = applicationContext
        Handler(Looper.getMainLooper()).postDelayed({ DawnScreen.show(context) }, 6_000)
    }
}
