package fi.tuska.beerclock.wear.datalayer

import android.util.Log
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import fi.tuska.beerclock.wear.CurrentBacStatus
import fi.tuska.beerclock.wear.WearDataContract
import fi.tuska.beerclock.wear.complication.CurrentBacComplicationService
import fi.tuska.beerclock.wear.complication.DailyUnitsComplicationService
import fi.tuska.beerclock.wear.saveState
import kotlinx.coroutines.runBlocking
import java.util.Locale

class DataListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        super.onDataChanged(dataEvents)
        dataEvents.use { events ->
            events.forEach { event ->
                // The service may be killed as soon as this callback returns,
                // so the work must complete synchronously (WEAR-01); the
                // callback already runs on a background thread
                if (event.type != DataEvent.TYPE_CHANGED) return@forEach
                if (event.dataItem.uri.path != WearDataContract.PATH_CURRENT_BAC) return@forEach

                val map = DataMapItem.fromDataItem(event.dataItem).dataMap
                val state = CurrentBacStatus.fromDataMap(map)
                Log.d(TAG, "Data event: $state")

                state.locale?.let { Locale.setDefault(it) }

                runBlocking {
                    state.saveState(context = applicationContext)
                    CurrentBacComplicationService.requestUpdate(applicationContext)
                    DailyUnitsComplicationService.requestUpdate(applicationContext)
                }
                Log.i(TAG, "Saved state and requested complication updates")
            }
        }
    }

    companion object {
        private const val TAG = "BeerDataListener"
    }
}
