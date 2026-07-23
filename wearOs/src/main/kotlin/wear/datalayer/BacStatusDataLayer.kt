package fi.tuska.beerclock.wear.datalayer

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import fi.tuska.beerclock.defaultTime
import fi.tuska.beerclock.wear.CurrentBacStatus
import fi.tuska.beerclock.wear.WearDataContract
import fi.tuska.beerclock.wear.saveState
import kotlinx.coroutines.tasks.await
import java.time.Instant

private const val TAG = "BacStatusDataLayer"

/**
 * Parses a phone-sent BAC status data item. Single place that reads the
 * DataMap keys on the watch side.
 */
fun CurrentBacStatus.Companion.fromDataMap(map: DataMap): CurrentBacStatus =
    CurrentBacStatus(
        languageTag = map.getString(WearDataContract.KEY_LOCALE)?.ifBlank { null },
        time = Instant.ofEpochMilli(map.getLong(WearDataContract.KEY_TIME, defaultTime)),
        dailyUnits = map.getDouble(WearDataContract.KEY_DAILY_UNITS),
        dayEndTime = Instant.ofEpochMilli(map.getLong(WearDataContract.KEY_DAY_END_TIME, defaultTime)),
        maxDailyUnits = map.getDouble(
            WearDataContract.KEY_MAX_DAILY_UNITS,
            WearDataContract.DEFAULT_MAX_DAILY_UNITS
        ),
        alcoholGrams = map.getDouble(WearDataContract.KEY_ALCOHOL_GRAMS),
        volumeOfDistribution = map.getDouble(
            WearDataContract.KEY_VOLUME_OF_DISTRIBUTION,
            WearDataContract.DEFAULT_VOLUME_OF_DISTRIBUTION
        ),
        maxBac = map.getDouble(WearDataContract.KEY_MAX_BAC, WearDataContract.DEFAULT_MAX_BAC),
    )

/**
 * Reads the current BAC status directly from the data layer, if the phone has
 * published one. Used at app startup so a fresh install / reboot shows real
 * data instead of defaults until the next push arrives (WEAR-02).
 */
suspend fun CurrentBacStatus.Companion.refreshFromDataLayer(context: Context) {
    try {
        val buffer = Wearable.getDataClient(context).dataItems.await()
        buffer.use { items ->
            val item = items.firstOrNull { it.uri.path == WearDataContract.PATH_CURRENT_BAC }
                ?: return
            val status = fromDataMap(DataMapItem.fromDataItem(item).dataMap)
            Log.i(TAG, "Refreshed BAC status from data layer")
            status.saveState(context)
        }
    } catch (e: Exception) {
        Log.w(TAG, "Could not refresh status from data layer", e)
    }
}
