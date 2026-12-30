package phone.alidrisi.telecom

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import phone.alidrisi.DaftarApplication

/**
 * Full Android Telecom InCallService required for ROLE_DIALER.
 * Handles incoming, dialing, active, holding, and multi-call states uniformly.
 */
class DaftarInCallService : InCallService() {

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            super.onStateChanged(call, state)
            CallManager.syncState(this@DaftarInCallService)
            if (state == Call.STATE_DISCONNECTED) {
                handleMissedCallIfApplicable(call)
            }
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            super.onDetailsChanged(call, details)
            CallManager.syncState(this@DaftarInCallService)
        }
    }

    override fun onCreate() {
        super.onCreate()
        CallManager.attachService(this)
    }

    override fun onDestroy() {
        CallManager.detachService(this)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        call.registerCallback(callback)
        CallManager.onCallAdded(this, call)

        val launchIntent = Intent(this, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        try {
            startActivity(launchIntent)
        } catch (_: Throwable) {
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callback)
        CallManager.onCallRemoved(this, call)
    }

    @Deprecated("Deprecated in Java")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        @Suppress("DEPRECATION")
        super.onCallAudioStateChanged(audioState)
        CallManager.onAudioStateChanged(audioState)
    }

    private fun handleMissedCallIfApplicable(call: Call) {
        val cause = call.details?.disconnectCause?.code
        if (cause == android.telecom.DisconnectCause.MISSED) {
            val number = call.details?.handle?.schemeSpecificPart.orEmpty()
            val (displayName, _, _) = CallManager.resolveCaller(number, call.details?.callerDisplayName)
            val app = applicationContext as? DaftarApplication
            val settings = runCatching {
                runBlocking { app?.settingsPreferences?.settingsFlow?.first() }
            }.getOrNull()
            if (settings == null || settings.missedCallNotifEnabled) {
                CallNotificationHelper.showMissedCallNotification(
                    context = this,
                    displayName = displayName,
                    number = number,
                    highPriority = settings?.missedCallHighPriority ?: true,
                    includeQuickReply = settings?.missedCallQuickReply ?: true
                )
            }
        }
    }
}
