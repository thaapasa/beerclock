package fi.tuska.beerclock.wear.complication

import android.app.PendingIntent
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.GoalProgressComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import fi.tuska.beerclock.wear.CurrentBacStatus
import fi.tuska.beerclock.wear.LocaleHelper
import fi.tuska.beerclock.wear.getState
import fi.tuska.beerclock.wear.presentation.BeerWearActivity
import java.time.Instant
import kotlin.math.max
import kotlin.math.min

abstract class RangedComplicationService(
    @param:DrawableRes @field:DrawableRes private val iconRes: Int,
    @param:StringRes @field:StringRes private val valueRes: Int,
    @param:StringRes @field:StringRes private val labelRes: Int,
) :
    SuspendingComplicationDataSourceService() {

    abstract fun toComplicationData(state: CurrentBacStatus, currentTime: Instant): RangedData
    abstract fun previewData(): RangedData

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val data = previewData()
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && type == ComplicationType.GOAL_PROGRESS -> createGoalProgressData(
                applicationContext, data
            )

            type == ComplicationType.RANGED_VALUE -> createRangedData(applicationContext, data)
            else -> null
        }
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val state = CurrentBacStatus.getState(applicationContext)

        // Resource lookups must go through the localized context — the
        // Locale.setDefault side effect alone only affects number formatting
        // (WEAR-05)
        val localizedContext = state.locale?.let {
            LocaleHelper.setCurrentLocale(applicationContext, it)
        } ?: applicationContext
        val data = toComplicationData(state, Instant.now())

        val tapAction =
            BeerWearActivity.getComplicationTapIntent(this, request.complicationInstanceId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && request.complicationType == ComplicationType.GOAL_PROGRESS) {
            return createGoalProgressData(localizedContext, data, tapAction)
        }
        return createRangedData(localizedContext, data, tapAction)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun createGoalProgressData(
        context: Context,
        data: RangedData,
        tapAction: PendingIntent? = null,
    ) =
        GoalProgressComplicationData.Builder(
            value = data.value,
            targetValue = data.max,
            contentDescription = createContentDescription(context),
        )
            .setTitle(createTitle(context, data))
            .setTapAction(tapAction)
            .setMonochromaticImage(createMonochromaticImage())
            .build()

    private fun createRangedData(
        context: Context,
        data: RangedData,
        tapAction: PendingIntent? = null,
    ) =
        RangedValueComplicationData.Builder(
            value = data.value,
            max = max(data.value, data.max),
            min = min(0f, data.value),
            contentDescription = createContentDescription(context),
        )
            .setTitle(createTitle(context, data))
            .setTapAction(tapAction)
            .setMonochromaticImage(createMonochromaticImage())
            .build()

    private fun createTitle(context: Context, data: RangedData) =
        PlainComplicationText.Builder(context.getString(valueRes, data.value)).build()

    private fun createMonochromaticImage() = MonochromaticImage.Builder(
        Icon.createWithResource(applicationContext, iconRes)
    ).build()

    private fun createContentDescription(context: Context) =
        PlainComplicationText.Builder(context.getString(labelRes)).build()

}

data class RangedData(val value: Float, val max: Float)

