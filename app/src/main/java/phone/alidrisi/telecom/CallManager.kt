package phone.alidrisi.telecom

import android.content.Context
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.VideoProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.core.ContactNameCrypto
import phone.alidrisi.data.model.ActiveCallUiState
import phone.alidrisi.data.model.AudioRouteOption
import phone.alidrisi.data.model.CallUiState
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.data.model.VoiceEffectPreset

/**
 * Central bridge between Android's Telecom InCallService and the Compose UI.
 * Handles all calls reported by the Telecom framework without single-call assumptions.
 */
object CallManager {
    private val _callState = MutableStateFlow(ActiveCallUiState())
    val callState: StateFlow<ActiveCallUiState> = _callState.asStateFlow()

    @Volatile
    private var inCallService: InCallService? = null

    private val trackedCalls = mutableListOf<Call>()
    private var knownContactsCache: List<ContactItem> = emptyList()

    fun updateContactsCache(contacts: List<ContactItem>) {
        knownContactsCache = contacts
    }

    fun attachService(service: InCallService) {
        inCallService = service
    }

    fun detachService(service: InCallService) {
        if (inCallService === service) {
            inCallService = null
        }
    }

    fun onCallAdded(context: Context, call: Call) {
        synchronized(trackedCalls) {
            if (!trackedCalls.contains(call)) {
                trackedCalls.add(call)
            }
        }
        syncState(context)
    }

    fun onCallRemoved(context: Context, call: Call) {
        synchronized(trackedCalls) {
            trackedCalls.remove(call)
        }
        if (trackedCalls.isEmpty() && !_callState.value.isPreviewMode) {
            _callState.value = ActiveCallUiState(state = CallUiState.DISCONNECTED)
            CallNotificationHelper.cancelActiveCallNotification(context)
        } else {
            syncState(context)
        }
    }

    @Suppress("DEPRECATION")
    fun onAudioStateChanged(audioState: CallAudioState) {
        val current = _callState.value
        val route = when (audioState.route) {
            CallAudioState.ROUTE_SPEAKER -> AudioRouteOption.SPEAKER
            CallAudioState.ROUTE_BLUETOOTH -> AudioRouteOption.BLUETOOTH
            CallAudioState.ROUTE_WIRED_HEADSET -> AudioRouteOption.WIRED_HEADSET
            else -> AudioRouteOption.EARPIECE
        }
        val available = mutableSetOf<AudioRouteOption>()
        if ((audioState.supportedRouteMask and CallAudioState.ROUTE_EARPIECE) != 0) available.add(AudioRouteOption.EARPIECE)
        if ((audioState.supportedRouteMask and CallAudioState.ROUTE_SPEAKER) != 0) available.add(AudioRouteOption.SPEAKER)
        if ((audioState.supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH) != 0) available.add(AudioRouteOption.BLUETOOTH)
        if ((audioState.supportedRouteMask and CallAudioState.ROUTE_WIRED_HEADSET) != 0) available.add(AudioRouteOption.WIRED_HEADSET)

        _callState.value = current.copy(
            isMuted = audioState.isMuted,
            audioRoute = route,
            availableRoutes = if (available.isEmpty()) setOf(AudioRouteOption.EARPIECE, AudioRouteOption.SPEAKER) else available
        )
    }

    fun resolveCaller(number: String, cnapName: String? = null): Triple<String, Boolean, String?> {
        val matchKey = ArabicTextUtils.phoneMatchKey(number)
        val contact = if (matchKey.isNotEmpty()) {
            knownContactsCache.firstOrNull { c ->
                c.phoneNumbers.any { ArabicTextUtils.phoneMatchKey(it.number) == matchKey }
            }
        } else null

        if (contact != null) {
            return Triple(contact.displayName, contact.isEncrypted, contact.photoUri)
        }
        val raw = cnapName.orEmpty()
        val isEnc = ContactNameCrypto.isEncrypted(raw)
        val name = ContactNameCrypto.decryptNameOrNull(raw) ?: raw.ifBlank { number }
        return Triple(name.ifBlank { number }, isEnc, null)
    }

    @Suppress("DEPRECATION")
    fun syncState(context: Context) {
        val snapshot = synchronized(trackedCalls) { trackedCalls.toList() }
        val primary = snapshot.firstOrNull { getCallStateCompat(it) == Call.STATE_RINGING }
            ?: snapshot.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
            ?: snapshot.firstOrNull { getCallStateCompat(it) == Call.STATE_DIALING || getCallStateCompat(it) == Call.STATE_CONNECTING }
            ?: snapshot.firstOrNull()

        if (primary == null) return
        val secondary = snapshot.firstOrNull { it !== primary }

        val details = primary.details
        val handleNumber = details?.handle?.schemeSpecificPart.orEmpty()
        val (displayName, isEnc, photoUri) = resolveCaller(handleNumber, details?.callerDisplayName)
        val rawState = getCallStateCompat(primary)
        val uiState = when (rawState) {
            Call.STATE_RINGING -> CallUiState.RINGING
            Call.STATE_DIALING, Call.STATE_CONNECTING -> CallUiState.DIALING
            Call.STATE_ACTIVE -> CallUiState.ACTIVE
            Call.STATE_HOLDING -> CallUiState.HOLDING
            Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> CallUiState.DISCONNECTED
            else -> CallUiState.DIALING
        }

        val secondaryName = secondary?.details?.let { d ->
            val num = d.handle?.schemeSpecificPart.orEmpty()
            resolveCaller(num, d.callerDisplayName).first
        }.orEmpty()

        val prev = _callState.value
        val connectTime = details?.connectTimeMillis?.takeIf { it > 0L }
            ?: if (uiState == CallUiState.ACTIVE && prev.connectTimeMillis == 0L) System.currentTimeMillis()
            else prev.connectTimeMillis

        val accountId = details?.accountHandle?.id.orEmpty()
        val slotGuess = when {
            accountId.contains("0") -> 0
            accountId.contains("1") -> 1
            else -> null
        }

        _callState.value = prev.copy(
            isPreviewMode = false,
            callId = details?.handle?.toString().orEmpty(),
            state = uiState,
            phoneNumber = handleNumber,
            displayName = displayName,
            isEncrypted = isEnc,
            photoUri = photoUri,
            simSlotIndex = slotGuess,
            isOnHold = uiState == CallUiState.HOLDING,
            connectTimeMillis = connectTime,
            hasSecondaryCall = secondary != null,
            secondaryCallName = secondaryName,
            canMergeCalls = snapshot.size >= 2
        )

        if (uiState == CallUiState.RINGING) {
            CallNotificationHelper.showIncomingCallNotification(context, displayName, handleNumber)
        } else if (uiState == CallUiState.ACTIVE || uiState == CallUiState.DIALING || uiState == CallUiState.HOLDING) {
            CallNotificationHelper.showOngoingCallNotification(context, displayName, handleNumber)
        }
    }

    @Suppress("DEPRECATION")
    private fun getCallStateCompat(call: Call): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details.state
        } else {
            call.state
        }
    }

    fun answer() {
        val current = _callState.value
        if (current.isPreviewMode) {
            _callState.value = current.copy(
                state = CallUiState.ACTIVE,
                connectTimeMillis = System.currentTimeMillis()
            )
            return
        }
        val ringing = synchronized(trackedCalls) {
            trackedCalls.firstOrNull { getCallStateCompat(it) == Call.STATE_RINGING }
        } ?: return
        ringing.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun reject(withMessage: Boolean = false, message: String? = null) {
        val current = _callState.value
        if (current.isPreviewMode) {
            endPreview()
            return
        }
        val ringing = synchronized(trackedCalls) {
            trackedCalls.firstOrNull { getCallStateCompat(it) == Call.STATE_RINGING }
        } ?: return
        ringing.reject(withMessage, message)
    }

    fun disconnect() {
        val current = _callState.value
        if (current.isPreviewMode) {
            endPreview()
            return
        }
        val active = synchronized(trackedCalls) {
            trackedCalls.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
                ?: trackedCalls.firstOrNull()
        } ?: return
        active.disconnect()
    }

    fun toggleHold() {
        val current = _callState.value
        if (current.isPreviewMode) {
            val nextHold = !current.isOnHold
            _callState.value = current.copy(
                isOnHold = nextHold,
                state = if (nextHold) CallUiState.HOLDING else CallUiState.ACTIVE
            )
            return
        }
        val call = synchronized(trackedCalls) { trackedCalls.firstOrNull() } ?: return
        if (getCallStateCompat(call) == Call.STATE_HOLDING) {
            call.unhold()
        } else {
            call.hold()
        }
    }

    fun toggleMute() {
        val current = _callState.value
        val next = !current.isMuted
        if (!current.isPreviewMode) {
            inCallService?.setMuted(next)
        }
        _callState.value = current.copy(isMuted = next)
    }

    @Suppress("DEPRECATION")
    fun setAudioRoute(route: AudioRouteOption) {
        val current = _callState.value
        if (!current.isPreviewMode) {
            val telecomRoute = when (route) {
                AudioRouteOption.SPEAKER -> CallAudioState.ROUTE_SPEAKER
                AudioRouteOption.BLUETOOTH -> CallAudioState.ROUTE_BLUETOOTH
                AudioRouteOption.WIRED_HEADSET -> CallAudioState.ROUTE_WIRED_HEADSET
                AudioRouteOption.EARPIECE -> CallAudioState.ROUTE_EARPIECE
            }
            inCallService?.setAudioRoute(telecomRoute)
        }
        _callState.value = current.copy(audioRoute = route)
    }

    fun playDtmf(digit: Char) {
        if (_callState.value.isPreviewMode) return
        val call = synchronized(trackedCalls) { trackedCalls.firstOrNull() } ?: return
        call.playDtmfTone(digit)
        call.stopDtmfTone()
    }

    fun swapCalls() {
        val calls = synchronized(trackedCalls) { trackedCalls.toList() }
        if (calls.size < 2) return
        val held = calls.firstOrNull { getCallStateCompat(it) == Call.STATE_HOLDING }
        val active = calls.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
        active?.hold()
        held?.unhold()
    }

    fun mergeCalls() {
        val calls = synchronized(trackedCalls) { trackedCalls.toList() }
        if (calls.size < 2) return
        calls[0].conference(calls[1])
    }

    fun setVoicePreset(preset: VoiceEffectPreset) {
        _callState.value = _callState.value.copy(activeVoicePreset = preset)
    }

    fun startPreviewCall(
        displayName: String,
        phoneNumber: String,
        incoming: Boolean,
        isEncrypted: Boolean,
        simSlot: Int = 0
    ) {
        _callState.value = ActiveCallUiState(
            isPreviewMode = true,
            callId = "preview",
            state = if (incoming) CallUiState.RINGING else CallUiState.ACTIVE,
            phoneNumber = phoneNumber,
            displayName = displayName,
            isEncrypted = isEncrypted,
            simSlotIndex = simSlot,
            simCarrierName = if (simSlot == 0) "SIM 1" else "SIM 2",
            connectTimeMillis = if (incoming) 0L else System.currentTimeMillis()
        )
    }

    fun endPreview() {
        if (_callState.value.isPreviewMode) {
            _callState.value = ActiveCallUiState(state = CallUiState.IDLE)
        }
    }

    fun clearIfDisconnected() {
        if (_callState.value.state == CallUiState.DISCONNECTED) {
            _callState.value = ActiveCallUiState(state = CallUiState.IDLE)
        }
    }
}
