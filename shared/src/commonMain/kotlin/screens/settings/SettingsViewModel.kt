package fi.tuska.beerclock.screens.settings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fi.tuska.beerclock.backup.isDataImportExportSupported
import fi.tuska.beerclock.backup.isJAlcoMeterImportSupported
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.settings.GlobalUserPreferences
import fi.tuska.beerclock.settings.UserStore
import fi.tuska.beerclock.ui.composables.ViewModel
import fi.tuska.beerclock.ui.composables.launch
import fi.tuska.beerclock.ui.theme.supportsDynamicTheme
import fi.tuska.beerclock.wear.WearSyncService
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

internal class SettingsViewModel(
    val snackbar: SnackbarHostState,
    // Initialize editors based on the global state
    private val prefs: GlobalUserPreferences = koinGet(),
    // Push updates to user prefs using the UserStore. The updates will be automatically
    // reflected in the global user prefs state as well.
    private val store: UserStore = koinGet(),
    private val wearSync: WearSyncService = koinGet(),
) : ViewModel() {

    val dynamicThemeSupported = supportsDynamicTheme()

    var settingsTab by mutableStateOf(SettingsTabs.USER)

    var locale by mutableStateOf(prefs.prefs.locale)
    var theme by mutableStateOf(prefs.prefs.theme)
    var dynamicPalette by mutableStateOf(prefs.prefs.dynamicPalette)
    var weightKg by mutableStateOf(prefs.prefs.weightKg)
    var gender by mutableStateOf(prefs.prefs.gender)
    var startOfDay by mutableStateOf(prefs.prefs.startOfDay)
    var gramsInUnit by mutableStateOf(prefs.prefs.alchoholGramsInUnit)
    var drivingLimitBac by mutableStateOf(prefs.prefs.drivingLimitBac)
    var maxBac by mutableStateOf(prefs.prefs.maxBac)
    var maxDailyUnits by mutableStateOf(prefs.prefs.maxDailyUnits)
    var maxWeeklyUnits by mutableStateOf(prefs.prefs.maxWeeklyUnits)

    fun volumeOfDistribution() = prefs.prefs.volumeOfDistribution
    fun alcoholBurnOffRate() = prefs.prefs.alcoholBurnOffRate

    // Settings the watch displays (or that affect its BAC math) push a fresh
    // status on change (WEAR-02); setters report whether the value changed
    fun saveWeight() = launch { if (store.setWeight(weightKg)) wearSync.triggerSync() }
    fun saveGender() = launch { if (store.setGender(gender)) wearSync.triggerSync() }
    fun saveStartOfDay() =
        launch { if (store.setStartOfDay(startOfDay)) wearSync.triggerSync() }
    fun saveGramsInUnitText() =
        launch { if (store.setAlcoholGramsInUnit(gramsInUnit)) wearSync.triggerSync() }
    fun saveLocale() = launch { if (store.setLocale(locale)) wearSync.triggerSync() }
    fun saveTheme() = launch { store.setTheme(theme) }
    fun saveDynamicPalette() = launch { store.setDynamicPalette(dynamicPalette) }
    fun saveDrivingLimitBac() = launch { store.setDrivingLimitBac(drivingLimitBac) }
    fun saveMaxBAC() = launch { if (store.setMAXBac(maxBac)) wearSync.triggerSync() }
    fun saveMaxDailyUnits() =
        launch { if (store.setMaxDailyUnits(maxDailyUnits)) wearSync.triggerSync() }
    fun saveMaxWeeklyUnits() = launch { store.setMaxWeeklyUnits(maxWeeklyUnits) }

    @Composable
    fun trackChanges() {
        // drop(1) skips each flow's initial emission: only actual edits save,
        // instead of every save firing once on first composition (ARCH-08h)
        LaunchedEffect(Unit) {
            launch { snapshotFlow { locale }.drop(1).collect { saveLocale() } }
            launch { snapshotFlow { theme }.drop(1).collect { saveTheme() } }
            launch { snapshotFlow { dynamicPalette }.drop(1).collect { saveDynamicPalette() } }
            launch { snapshotFlow { weightKg }.drop(1).collect { saveWeight() } }
            launch { snapshotFlow { gender }.drop(1).collect { saveGender() } }
            launch { snapshotFlow { startOfDay }.drop(1).collect { saveStartOfDay() } }
            launch { snapshotFlow { gramsInUnit }.drop(1).collect { saveGramsInUnitText() } }
            launch { snapshotFlow { drivingLimitBac }.drop(1).collect { saveDrivingLimitBac() } }
            launch { snapshotFlow { maxBac }.drop(1).collect { saveMaxBAC() } }
            launch { snapshotFlow { maxDailyUnits }.drop(1).collect { saveMaxDailyUnits() } }
            launch { snapshotFlow { maxWeeklyUnits }.drop(1).collect { saveMaxWeeklyUnits() } }
        }
    }

    val canImportExportDb by lazy { isDataImportExportSupported() }
    val canImportFromJAlcoMeter by lazy { isJAlcoMeterImportSupported() }
    val showImportTab by lazy { canImportExportDb || canImportFromJAlcoMeter }

}
