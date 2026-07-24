package fi.tuska.beerclock.settings

import fi.tuska.beerclock.localization.AppLocale
import fi.tuska.beerclock.testutil.FakePreferenceStore
import fi.tuska.beerclock.ui.theme.ThemeSelection
import fi.tuska.beerclock.util.toPrefsString
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class UserStoreLoadTest {

    /**
     * Regression test for BUG-01: every preference that the setters persist
     * must be read back by load(). Seeds all keys with non-default values so
     * a missing read shows up as the default leaking through.
     */
    @Test
    fun loadRestoresAllPersistedPreferences() {
        val store = FakePreferenceStore()
        val keys = UserStore.PreferenceKeys
        store.values[keys.locale] = AppLocale.FI.name
        store.values[keys.theme] = ThemeSelection.DARK.name
        store.values[keys.hasAgreedDisclosure] = "true"
        store.values[keys.dynamicPalette] = "false"
        store.values[keys.weight] = "62.5"
        store.values[keys.gender] = Gender.FEMALE.name
        store.values[keys.startOfDay] = LocalTime(6, 30).toPrefsString()
        store.values[keys.alchoholGramsInUnit] = "10.0"
        store.values[keys.drivingLimitBac] = "0.2"
        store.values[keys.maxBac] = "2.0"
        store.values[keys.maxDailyUnits] = "5.0"
        store.values[keys.maxWeeklyUnits] = "10.0"

        val loaded = UserStore.load(store)

        val expected = UserPreferences(
            locale = AppLocale.FI,
            theme = ThemeSelection.DARK,
            hasAgreedDisclosure = true,
            dynamicPalette = false,
            weightKg = 62.5,
            gender = Gender.FEMALE,
            startOfDay = LocalTime(6, 30),
            alchoholGramsInUnit = 10.0,
            drivingLimitBac = 0.2,
            maxBac = 2.0,
            maxDailyUnits = 5.0,
            maxWeeklyUnits = 10.0,
        )
        assertEquals(expected, loaded)
    }

    @Test
    fun loadFallsBackToDefaultsOnEmptyStore() {
        assertEquals(UserPreferences(), UserStore.load(FakePreferenceStore()))
    }

    @Test
    fun loadFallsBackToDefaultsOnInvalidValues() {
        val store = FakePreferenceStore()
        val keys = UserStore.PreferenceKeys
        store.values[keys.gender] = "OTHER"
        store.values[keys.weight] = "not-a-number"
        store.values[keys.startOfDay] = "garbage"
        store.values[keys.theme] = "NEON"
        store.values[keys.drivingLimitBac] = "invalid"
        assertEquals(UserPreferences(), UserStore.load(store))
    }
}
