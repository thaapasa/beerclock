package fi.tuska.beerclock.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import fi.tuska.beerclock.logging.getLogger
import kotlinx.coroutines.tasks.await
import org.koin.java.KoinJavaComponent.inject
import kotlin.coroutines.cancellation.CancellationException

private val logger = getLogger("WearSync")

actual fun isWatchSupported(): Boolean = true

actual suspend fun sendCurrentBacStatusToWatch(status: CurrentBacStatus) {
    val context: Context by inject(Context::class.java)
    val dataClient = Wearable.getDataClient(context)

    try {
        val request = PutDataMapRequest.create(WearDataContract.PATH_CURRENT_BAC).apply {
            dataMap.putString(WearDataContract.KEY_LOCALE, status.locale?.toLanguageTag() ?: "")
            dataMap.putLong(WearDataContract.KEY_TIME, status.time.toEpochMilliseconds())
            dataMap.putDouble(WearDataContract.KEY_DAILY_UNITS, status.dailyUnits)
            dataMap.putDouble(WearDataContract.KEY_MAX_DAILY_UNITS, status.maxDailyUnits)
            dataMap.putLong(WearDataContract.KEY_DAY_END_TIME, status.dayEndTime.toEpochMilliseconds())
            dataMap.putDouble(WearDataContract.KEY_ALCOHOL_GRAMS, status.alcoholGrams)
            dataMap.putDouble(
                WearDataContract.KEY_VOLUME_OF_DISTRIBUTION,
                status.volumeOfDistribution
            )
            dataMap.putDouble(WearDataContract.KEY_MAX_BAC, status.maxBac)
        }
            .asPutDataRequest()
            .setUrgent()

        val result = dataClient.putDataItem(request).await()

        logger.debug("Saved BAC status to data item")
    } catch (cancellationException: CancellationException) {
        throw cancellationException
    } catch (e: Exception) {
        logger.warn("Saving data failed: $e")
    }
}
