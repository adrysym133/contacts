package phone.alidrisi.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import phone.alidrisi.DaftarApplication
import phone.alidrisi.data.model.CallUiState

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            CallNotificationHelper.ACTION_ANSWER -> {
                CallManager.answer()
                val launch = Intent(context, InCallActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(launch)
            }
            CallNotificationHelper.ACTION_DECLINE -> {
                if (CallManager.callState.value.state == CallUiState.RINGING) {
                    CallManager.reject()
                } else {
                    CallManager.disconnect()
                }
                CallNotificationHelper.cancelActiveCallNotification(context)
            }
            CallNotificationHelper.ACTION_CALLBACK -> {
                val number = intent.getStringExtra(CallNotificationHelper.EXTRA_NUMBER).orEmpty()
                if (number.isNotBlank()) {
                    val app = context.applicationContext as? DaftarApplication
                    app?.simManager?.placeCall(number)
                }
            }
            CallNotificationHelper.ACTION_DISMISS -> {
                CallNotificationHelper.cancelActiveCallNotification(context)
            }
        }
    }
}
