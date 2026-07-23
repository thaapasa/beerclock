package fi.tuska.beerclock.settings

import fi.tuska.beerclock.localization.AppLocale
import fi.tuska.beerclock.logging.getLogger
import fi.tuska.beerclock.ui.theme.ThemeSelection
import fi.tuska.beerclock.util.fromPrefsString
import fi.tuska.beerclock.util.safeToDouble
import fi.tuska.beerclock.util.toPrefsString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalTime
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

internal class UserStore : KoinComponent {
    private val store: PreferenceStore = get()
    private val prefs: GlobalUserPreferences = get()

    suspend fun setLocale(locale: AppLocale?): Boolean =
        setPref({ prefs.prefs.locale == locale }, PreferenceKeys.locale, locale?.name ?: "") { copy(locale = locale) }

    suspend fun setTheme(theme: ThemeSelection): Boolean =
        setPref({ prefs.prefs.theme == theme }, PreferenceKeys.theme, theme.name) { copy(theme = theme) }

    suspend fun setDynamicPalette(dynamicPalette: Boolean): Boolean =
        setPref({ prefs.prefs.dynamicPalette == dynamicPalette }, PreferenceKeys.dynamicPalette, dynamicPalette.toString()) { copy(dynamicPalette = dynamicPalette) }

    suspend fun setHasAgreedDisclosure(hasAgreed: Boolean): Boolean =
        setPref({ prefs.prefs.hasAgreedDisclosure == hasAgreed }, PreferenceKeys.hasAgreedDisclosure, hasAgreed.toString()) { copy(hasAgreedDisclosure = hasAgreed) }

    suspend fun setGender(gender: Gender): Boolean =
        setPref({ prefs.prefs.gender == gender }, PreferenceKeys.gender, gender.toString()) { copy(gender = gender) }

    suspend fun setWeight(weight: Double): Boolean =
        setPref({ prefs.prefs.weightKg == weight }, PreferenceKeys.weight, weight.toString()) { copy(weightKg = weight) }

    suspend fun setStartOfDay(startOfDay: LocalTime): Boolean =
        setPref({ prefs.prefs.startOfDay == startOfDay }, PreferenceKeys.startOfDay, startOfDay.toPrefsString()) { copy(startOfDay = startOfDay) }

    suspend fun setAlcoholGramsInUnit(gramsInUnit: Double): Boolean =
        setPref({ prefs.prefs.alchoholGramsInUnit == gramsInUnit }, PreferenceKeys.alchoholGramsInUnit, gramsInUnit.toString()) { copy(alchoholGramsInUnit = gramsInUnit) }

    suspend fun setDrivingLimitBac(drivingLimitBac: Double): Boolean =
        setPref({ prefs.prefs.drivingLimitBac == drivingLimitBac }, PreferenceKeys.drivingLimitBac, drivingLimitBac.toString()) { copy(drivingLimitBac = drivingLimitBac) }

    suspend fun setMAXBac(bac: Double): Boolean =
        setPref({ prefs.prefs.maxBac == bac }, PreferenceKeys.maxBac, bac.toString()) { copy(maxBac = bac) }

    suspend fun setMaxDailyUnits(units: Double): Boolean =
        setPref({ prefs.prefs.maxDailyUnits == units }, PreferenceKeys.maxDailyUnits, units.toString()) { copy(maxDailyUnits = units) }

    suspend fun setMaxWeeklyUnits(units: Double): Boolean =
        setPref({ prefs.prefs.maxWeeklyUnits == units }, PreferenceKeys.maxWeeklyUnits, units.toString()) { copy(maxWeeklyUnits = units) }

    private val mutex = Mutex()

    /**
     * Updates one preference: the changed-check, in-memory update and the
     * persisted write happen under one mutex so concurrent saves cannot lose
     * updates, and the write is NonCancellable so memory and disk cannot
     * diverge when the calling scope dies mid-save (BUG-12).
     *
     * @return true if the value changed
     */
    private suspend fun setPref(
        isUnchanged: () -> Boolean,
        stateKey: String,
        stringified: String,
        update: UserPreferences.() -> UserPreferences,
    ): Boolean = mutex.withLock {
        if (isUnchanged()) {
            return@withLock false
        }
        prefs.update(prefs.prefs.update())
        withContext(Dispatchers.IO + NonCancellable) {
            store.setString(stateKey, stringified)
        }
        true
    }

    object PreferenceKeys {
        const val locale = "prefs.user.locale"
        const val theme = "prefs.user.theme"
        const val hasAgreedDisclosure = "prefs.user.hasAgreedDisclosure"
        const val dynamicPalette = "prefs.user.dynamicPalette"
        const val weight = "prefs.user.weight"
        const val gender = "prefs.user.gender"
        const val startOfDay = "prefs.user.startOfDay"
        const val alchoholGramsInUnit = "prefs.user.alchoholGramsInUnit"
        const val drivingLimitBac = "prefs.user.drivingLimitBac"
        const val maxBac = "prefs.user.maxBAC"
        const val maxDailyUnits = "prefs.user.maxDailyUnits"
        const val maxWeeklyUnits = "prefs.user.maxWeeklyUnits"
    }

    companion object {
        /**
         * Loads the user preferences from the preference store. Falls back to defaults
         * in case values are missing or if invalid values are stored to the preferences.
         *
         * This is called once during app startup. Further changes are automatically applied
         * to the global user prefs state managed by Koin.
         *
         * For simplicity and ease-of-use, this is now just performed on the main UI thread.
         */
        fun load(store: PreferenceStore): UserPreferences {
            val defaults = UserPreferences()

            val genderStr = store.getString(PreferenceKeys.gender, defaults.gender.toString())
            val startOfDayStr =
                store.getString(PreferenceKeys.startOfDay, defaults.startOfDay.toPrefsString())
            val localeStr = store.getString(PreferenceKeys.locale, defaults.locale?.name ?: "")
            val themeStr = store.getString(PreferenceKeys.theme, defaults.theme.name)

            return UserPreferences(
                weightKg = store.getDouble(PreferenceKeys.weight, defaults.weightKg),
                gender = Gender.safeValueOf(genderStr) ?: defaults.gender,
                hasAgreedDisclosure = store.getBoolean(
                    PreferenceKeys.hasAgreedDisclosure,
                    defaults.hasAgreedDisclosure
                ),
                startOfDay = LocalTime.fromPrefsString(startOfDayStr) ?: defaults.startOfDay,
                alchoholGramsInUnit = store.getDouble(
                    PreferenceKeys.alchoholGramsInUnit,
                    defaults.alchoholGramsInUnit
                ),
                locale = AppLocale.forName(localeStr),
                theme = ThemeSelection.forName(themeStr),
                dynamicPalette = store.getBoolean(
                    PreferenceKeys.dynamicPalette,
                    defaults.dynamicPalette
                ),
                drivingLimitBac = store.getDouble(
                    PreferenceKeys.drivingLimitBac,
                    defaults.drivingLimitBac
                ),
                maxBac = store.getDouble(PreferenceKeys.maxBac, defaults.maxBac),
                maxDailyUnits = store.getDouble(
                    PreferenceKeys.maxDailyUnits,
                    defaults.maxDailyUnits
                ),
                maxWeeklyUnits = store.getDouble(
                    PreferenceKeys.maxWeeklyUnits,
                    defaults.maxWeeklyUnits
                ),
            )
        }
    }
}

fun PreferenceStore.getDouble(key: String, default: Double): Double {
    val str = getString(key, default.toString())
    return safeToDouble(str) ?: default
}

fun PreferenceStore.getBoolean(key: String, default: Boolean): Boolean {
    val str = getString(key, default.toString())
    return str.lowercase() == "true"
}
