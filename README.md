# FAJR · فَجْر

A calm Android app for one moment of the day: dawn. It counts down to Fajr, then, once Fajr has
entered, counts down to sunrise — the end of the time to pray it.

- **On-device astronomy.** Fajr and sunrise are calculated from the sun's position on the phone.
  No network, no account, and your location never leaves the device.
- **Ten calculation methods** (Muslim World League, Umm al-Qura, Egyptian, Karachi, ISNA, Diyanet,
  Gulf, JAKIM, MUIS, Tehran) plus a ±30 minute adjustment to match your mosque.
- **Reminders** at Fajr and a configurable warning before sunrise (10–30 min), restored after
  reboot and time-zone changes.
- **High latitudes** fall back to the angle-based rule when the sun never reaches the Fajr angle;
  such times are marked "estimated".
- English and Arabic (RTL), Gregorian and Hijri (Umm al-Qura) dates.

## Build

Requirements: Android SDK (compileSdk 36) and a **JDK 17+** (a full JDK, not a JRE).

```sh
./gradlew testDebugUnitTest   # astronomy + phase tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug        # onto a connected device
```

Or open the folder in Android Studio.

## Layout

| Path | What |
| --- | --- |
| `app/src/main/java/com/fajr/app/prayer/` | Solar calculation, methods, night / Fajr-window / day phases |
| `app/src/main/java/com/fajr/app/reminder/` | Exact alarms, notifications, reboot rescheduling |
| `app/src/main/java/com/fajr/app/ui/` | Compose screens, dawn arc, theme |
| `assets/icon/` | Icon master SVG and exported PNGs (full, adaptive layers, Play Store 512) |
