package com.fajr.app.prayer

/**
 * Fajr is defined by how far the sun sits below the horizon when the first light of true dawn
 * appears. Authorities differ on that angle; these are the widely used conventions.
 */
enum class CalculationMethod(val fajrAngle: Double) {
    MUSLIM_WORLD_LEAGUE(18.0),
    UMM_AL_QURA(18.5),
    EGYPTIAN(19.5),
    KARACHI(18.0),
    ISNA(15.0),
    TURKEY_DIYANET(18.0),
    GULF(19.5),
    MALAYSIA_JAKIM(20.0),
    SINGAPORE(20.0),
    TEHRAN(17.7);

    companion object {
        val DEFAULT = MUSLIM_WORLD_LEAGUE

        fun fromName(name: String?): CalculationMethod =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
