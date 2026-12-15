package com.khoryz666.waypoint.work

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.khoryz666.waypoint.MainActivity
import com.khoryz666.waypoint.timer.Notifications

/**
 * Intents for the evening check-in notification (11-Pause). Tapping opens Routes.PAUSE; each
 * action carries what it should do for MainActivity/navigation to handle. Extras follow the
 * existing Notifications pattern so no new manifest entry is needed.
 */
object CheckInIntents {
    const val DESTINATION_PAUSE = "PAUSE"
    const val EXTRA_ACTION = "checkInAction"
    const val ACTION_START = "start"
    const val ACTION_TOMORROW = "tomorrow"
    const val ACTION_NOT_TONIGHT = "notTonight"
    const val EXTRA_STEP = "checkInStepId"

    fun openPause(context: Context, stepId: Long): PendingIntent = pending(
        context,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(Notifications.EXTRA_DESTINATION, DESTINATION_PAUSE)
            .putExtra(EXTRA_STEP, stepId),
        requestCode = 200,
    )

    fun action(context: Context, action: String, stepId: Long, requestCode: Int): PendingIntent = pending(
        context,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_ACTION, action)
            .putExtra(EXTRA_STEP, stepId),
        requestCode,
    )

    private fun pending(context: Context, intent: Intent, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}
