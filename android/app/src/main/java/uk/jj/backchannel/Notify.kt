package uk.jj.backchannel

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import uk.jj.backchannel.ui.MainActivity

object Notify {
    private const val CH_STATUS = "status"
    private const val CH_MESSAGES = "messages"
    const val ID_SERVICE = 1
    private const val ID_MESSAGE = 2
    private const val ID_LOCKED = 3

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_STATUS, Str.t(R.string.connection), NotificationManager.IMPORTANCE_LOW).apply {
                description = Str.t(R.string.shows_that_backchannel_is_running_so)
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_MESSAGES, Str.t(R.string.messages), NotificationManager.IMPORTANCE_HIGH).apply {
                description = Str.t(R.string.tells_you_a_message_has_arrived)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun service(context: Context, text: String): Notification =
        Notification.Builder(context, CH_STATUS)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(Str.t(R.string.backchannel_is_running))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openApp(context))
            .build()

    /** Deliberately says nothing about who or what. */
    fun message(context: Context) {
        if (!allowed(context)) return
        val n = Notification.Builder(context, CH_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Backchannel")
            .setContentText(Str.t(R.string.new_message))
            .setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openApp(context))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(ID_MESSAGE, n)
    }

    fun clearMessage(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.cancel(ID_MESSAGE)
        nm.cancel(ID_LOCKED)
    }

    /** Shown after the phone restarts: nothing can arrive until the app is unlocked once. */
    fun locked(context: Context) {
        if (!allowed(context)) return
        val n = Notification.Builder(context, CH_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(Str.t(R.string.backchannel_is_locked))
            .setContentText(Str.t(R.string.open_it_and_unlock_to_receive))
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(ID_LOCKED, n)
    }
}
