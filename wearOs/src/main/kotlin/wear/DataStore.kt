package fi.tuska.beerclock.wear

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import fi.tuska.beerclock.defaultTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "CurrentBacStatus")

private val LOCALE = stringPreferencesKey(WearDataContract.KEY_LOCALE)
private val UPDATE_TIME = longPreferencesKey("updateTime")
private val MAX_DAILY_UNITS = doublePreferencesKey(WearDataContract.KEY_MAX_DAILY_UNITS)
private val DAILY_UNITS = doublePreferencesKey(WearDataContract.KEY_DAILY_UNITS)
private val DAY_END_TIME = longPreferencesKey(WearDataContract.KEY_DAY_END_TIME)
private val ALCOHOL_GRAMS = doublePreferencesKey(WearDataContract.KEY_ALCOHOL_GRAMS)
private val VOLUME_OF_DISTRIBUTION = doublePreferencesKey(WearDataContract.KEY_VOLUME_OF_DISTRIBUTION)
private val MAX_BAC = doublePreferencesKey(WearDataContract.KEY_MAX_BAC)


fun CurrentBacStatus.Companion.flowCurrentState(context: Context): Flow<CurrentBacStatus> =
    context.dataStore.data
        .map { preferences ->
            CurrentBacStatus(
                languageTag = preferences[LOCALE]?.ifBlank { null },
                time = Instant.ofEpochMilli(preferences[UPDATE_TIME] ?: defaultTime),
                dailyUnits = preferences[DAILY_UNITS] ?: 0.0,
                dayEndTime = Instant.ofEpochMilli(preferences[DAY_END_TIME] ?: defaultTime),
                maxDailyUnits = preferences[MAX_DAILY_UNITS]
                    ?: CurrentBacStatus.DEFAULT_MAX_DAILY_UNITS,
                alcoholGrams = preferences[ALCOHOL_GRAMS] ?: 0.0,
                volumeOfDistribution = preferences[VOLUME_OF_DISTRIBUTION]
                    ?: WearDataContract.DEFAULT_VOLUME_OF_DISTRIBUTION,
                maxBac = preferences[MAX_BAC] ?: CurrentBacStatus.DEFAULT_MAX_BAC,
            )
        }

suspend fun CurrentBacStatus.Companion.getState(context: Context): CurrentBacStatus =
    flowCurrentState(context).first()


suspend fun CurrentBacStatus.saveState(
    context: Context,
) {
    context.dataStore.edit { settings ->
        settings[LOCALE] = languageTag ?: ""
        settings[UPDATE_TIME] = time.toEpochMilli()
        settings[DAILY_UNITS] = dailyUnits
        settings[MAX_DAILY_UNITS] = maxDailyUnits
        settings[DAY_END_TIME] = dayEndTime.toEpochMilli()
        settings[ALCOHOL_GRAMS] = alcoholGrams
        settings[VOLUME_OF_DISTRIBUTION] = volumeOfDistribution
        settings[MAX_BAC] = maxBac
    }
}
