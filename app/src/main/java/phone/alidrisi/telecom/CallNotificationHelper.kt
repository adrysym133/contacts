package phone.alidrisi.telecom

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import phone.alidrisi.R

object CallNotificationHelper {
    const val CHANNEL_CALLS = "daftar_calls_channel"
    const val CHANNEL_MISSED = "daftar_missed_channel"
    private const val NOTIF_ACTIVE_CALL_ID = 1001
    private const val NOTIF_MISSED_CALL_BASE = 2000

    const val ACTION_ANSWER = "phone.alidrisi.action.ANSWER_CALL"
    const val ACTION_DECLINE = "phone.alidrisi.action.DECLINE_CALL"
    const val ACTION_CALLBACK = "phone.alidrisi.action.CALLBACK"
    const val ACTION_DISMISS = "phone.alidrisi.action.DISMISS"
    const val EXTRA_NUMBER = "extra_number"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val callsChannel = NotificationChannel(
            CHANNEL_CALLS,
            context.getString(R.string.notification_channel_calls),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(null, null)
            enableVibration(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val missedChannel = NotificationChannel(
            CHANNEL_MISSED,
            context.getString(R.string.notification_channel_missed),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            enableVibration(true)
        }

        nm.createNotificationChannel(callsChannel)
        nm.createNotificationChannel(missedChannel)
    }

    fun showIncomingCallNotification(context: Context, displayName: String, number: String) {
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val fullScreenIntent = Intent(context, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context, 0, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val answerPi = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, CallActionReceiver::class.java).setAction(ACTION_ANSWER),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val declinePi = PendingIntent.getBroadcast(
            context, 2,
            Intent(context, CallActionReceiver::class.java).setAction(ACTION_DECLINE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_dialer_fg_art)
            .setContentTitle(displayName.ifBlank { number })
            .setContentText("مكالمة واردة • $number")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .addAction(0, "رفض", declinePi)
            .addAction(0, "رد", answerPi)
            .build()

        nm.notify(NOTIF_ACTIVE_CALL_ID, notification)
    }

    fun showOngoingCallNotification(context: Context, displayName: String, number: String) {
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val pi = PendingIntent.getActivity(
            context, 0,
            Intent(context, InCallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val hangupPi = PendingIntent.getBroadcast(
            context, 3,
            Intent(context, CallActionReceiver::class.java).setAction(ACTION_DECLINE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_dialer_fg_art)
            .setContentTitle(displayName.ifBlank { number })
            .setContentText("مكالمة جارية")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setContentIntent(pi)
            .addAction(0, "إنهاء", hangupPi)
            .build()

        nm.notify(NOTIF_ACTIVE_CALL_ID, notification)
    }

    fun showMissedCallNotification(
        context: Context,
        displayName: String,
        number: String,
        highPriority: Boolean = true,
        includeQuickReply: Boolean = true
    ) {
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val callbackPi = PendingIntent.getBroadcast(
            context, number.hashCode(),
            Intent(context, CallActionReceiver::class.java)
                .setAction(ACTION_CALLBACK)
                .putExtra(EXTRA_NUMBER, number),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_MISSED)
            .setSmallIcon(R.drawable.ic_dialer_fg_art)
            .setContentTitle("مكالمة فائتة")
            .setContentText(displayName.ifBlank { number })
            .setPriority(if (highPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .addAction(0, "معاودة الاتصال", callbackPi)

        if (includeQuickReply && number.isNotBlank()) {
            val smsIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.fromParts("sms", number, null))
            val smsPi = PendingIntent.getActivity(
                context, number.hashCode() + 7, smsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "رسالة", smsPi)
        }

        nm.notify(NOTIF_MISSED_CALL_BASE + (number.hashCode() and 0x7FF), builder.build())
    }

    fun cancelActiveCallNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(NOTIF_ACTIVE_CALL_ID)
    }
}
