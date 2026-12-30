package phone.alidrisi.data.model

import android.telecom.PhoneAccountHandle

enum class CallType {
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED,
    BLOCKED
}

enum class PhoneLabel(val ar: String, val en: String) {
    MOBILE("جوال", "Mobile"),
    WORK("عمل", "Work"),
    HOME("منزل", "Home"),
    OTHER("أخرى", "Other")
}

data class PhoneNumberEntry(
    val number: String,
    val label: PhoneLabel = PhoneLabel.MOBILE,
    val isPrimary: Boolean = false
)

data class ContactItem(
    val id: Long,
    val lookupKey: String,
    val displayName: String,          // Always decrypted inside Daftar
    val rawSystemName: String,        // Exact value stored in ContactsContract (may be long encrypted blob)
    val isEncrypted: Boolean,
    val phoneNumbers: List<PhoneNumberEntry>,
    val emails: List<String> = emptyList(),
    val address: String = "",
    val organization: String = "",
    val notes: String = "",
    val photoUri: String? = null,
    val isFavorite: Boolean = false,
    val groups: Set<String> = emptySet(),
    val accountName: String? = null,
    val accountType: String? = null,
    val lastUpdated: Long = 0L
) {
    val primaryPhone: String
        get() = phoneNumbers.firstOrNull { it.isPrimary }?.number
            ?: phoneNumbers.firstOrNull()?.number.orEmpty()
}

data class CallLogItem(
    val id: Long,
    val number: String,
    val displayName: String,
    val rawSystemName: String = "",
    val isEncrypted: Boolean = false,
    val isKnownContact: Boolean = false,
    val contactId: Long? = null,
    val photoUri: String? = null,
    val type: CallType,
    val timestamp: Long,
    val durationSeconds: Long,
    val subscriptionId: Int? = null,
    val simSlotIndex: Int? = null,
    val simCarrierName: String? = null,
    val note: String = ""
)

data class SimInfo(
    val subscriptionId: Int,
    val slotIndex: Int, // 0 = SIM 1, 1 = SIM 2
    val displayName: String,
    val carrierName: String,
    val number: String,
    val isEmbedded: Boolean,
    val iconTint: Int,
    val phoneAccountHandle: PhoneAccountHandle? = null
) {
    val labelAr: String get() = "شريحة ${slotIndex + 1}"
    val labelEn: String get() = "SIM ${slotIndex + 1}"
}

data class DuplicateCluster(
    val key: String,
    val reason: String,
    val contacts: List<ContactItem>
)

enum class DefaultSimPreference(val value: Int) {
    ASK_EVERY_TIME(-1),
    SIM_1(0),
    SIM_2(1);

    companion object {
        fun fromValue(v: Int): DefaultSimPreference = entries.firstOrNull { it.value == v } ?: ASK_EVERY_TIME
    }
}

enum class ContactSortOrder {
    FIRST_NAME,
    LAST_NAME,
    RECENT
}

enum class VoiceEffectPreset(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val pitchFactor: Float,
    val echoMix: Float,
    val robotize: Boolean,
    val bandpassRadio: Boolean,
    val whisperNoise: Boolean
) {
    NORMAL(
        "normal", "صوت طبيعي", "Normal",
        "بدون أي تعديل صوتي", "No audio modification",
        1.0f, 0f, false, false, false
    ),
    DEEP(
        "deep", "صوت عميق", "Deep Voice",
        "خفض طبقة الصوت لنبرة رخيمة وعميقة", "Lower pitch for a deep resonant tone",
        0.74f, 0f, false, false, false
    ),
    HIGH(
        "high", "صوت مرتفع", "High Pitch",
        "رفع طبقة الصوت لإخفاء البصمة الصوتية", "Raise pitch to mask vocal timbre",
        1.32f, 0f, false, false, false
    ),
    ROBOT(
        "robot", "صوت آلي", "Robot",
        "تعديل حلقي رقمي لإخفاء هوية المتحدث", "Ring-modulated digital voice mask",
        0.92f, 0.1f, true, false, false
    ),
    RADIO(
        "radio", "راديو قديم", "Vintage Radio",
        "تصفية ترددية تشبه اللاسلكي", "Band-pass walkie-talkie filter",
        1.0f, 0f, false, true, false
    ),
    ECHO(
        "echo", "صدى خفيف", "Light Echo",
        "إضافة صدى مكاني لطيف", "Subtle spatial reverberation",
        0.98f, 0.35f, false, false, false
    ),
    WHISPER(
        "whisper", "همس مشفّر", "Masked Whisper",
        "تخفيف النبرة مع تمويه الضجيج الخلفي", "Soft masked vocal texture",
        1.06f, 0.12f, false, true, true
    )
}

enum class AudioRouteOption {
    EARPIECE,
    SPEAKER,
    BLUETOOTH,
    WIRED_HEADSET
}

data class ActiveCallUiState(
    val isPreviewMode: Boolean = false,
    val callId: String = "",
    val state: CallUiState = CallUiState.IDLE,
    val phoneNumber: String = "",
    val displayName: String = "",
    val isEncrypted: Boolean = false,
    val photoUri: String? = null,
    val simSlotIndex: Int? = null,
    val simCarrierName: String? = null,
    val isMuted: Boolean = false,
    val isOnHold: Boolean = false,
    val audioRoute: AudioRouteOption = AudioRouteOption.EARPIECE,
    val availableRoutes: Set<AudioRouteOption> = setOf(AudioRouteOption.EARPIECE, AudioRouteOption.SPEAKER),
    val connectTimeMillis: Long = 0L,
    val activeVoicePreset: VoiceEffectPreset = VoiceEffectPreset.NORMAL,
    val hasSecondaryCall: Boolean = false,
    val secondaryCallName: String = "",
    val canMergeCalls: Boolean = false
)

enum class CallUiState {
    IDLE,
    RINGING,
    DIALING,
    ACTIVE,
    HOLDING,
    DISCONNECTED
}

data class DevicePermissionStatus(
    val hasContactsRead: Boolean = false,
    val hasContactsWrite: Boolean = false,
    val hasPhoneState: Boolean = false,
    val hasPhoneNumbers: Boolean = false,
    val hasCallPhone: Boolean = false,
    val hasAnswerCalls: Boolean = false,
    val hasCallLogRead: Boolean = false,
    val hasCallLogWrite: Boolean = false,
    val hasNotifications: Boolean = false,
    val hasRecordAudio: Boolean = false,
    val isDefaultDialer: Boolean = false
) {
    val allCoreGranted: Boolean
        get() = hasContactsRead && hasPhoneState && hasCallPhone && hasCallLogRead && isDefaultDialer

    val grantedCount: Int
        get() = listOf(
            hasContactsRead, hasContactsWrite, hasPhoneState, hasPhoneNumbers,
            hasCallPhone, hasAnswerCalls, hasCallLogRead, hasCallLogWrite,
            hasNotifications, hasRecordAudio, isDefaultDialer
        ).count { it }

    val totalCount: Int = 11
}
