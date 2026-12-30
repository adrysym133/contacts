package phone.alidrisi.telecom

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.core.VoiceChangerEngine
import phone.alidrisi.data.model.ActiveCallUiState
import phone.alidrisi.data.model.AudioRouteOption
import phone.alidrisi.data.model.CallUiState
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.data.model.VoiceEffectPreset
import phone.alidrisi.ui.screens.VoiceChangerSheetContent
import phone.alidrisi.ui.theme.CallAcceptGreen
import phone.alidrisi.ui.theme.CallEndCrimson
import phone.alidrisi.ui.theme.EncryptedShieldGold
import phone.alidrisi.ui.theme.InCallDeepBg
import phone.alidrisi.ui.theme.InCallElevatedSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InCallScreen(
    callState: ActiveCallUiState,
    isArabic: Boolean,
    useArabicNumerals: Boolean,
    contactsProvider: () -> List<ContactItem>,
    voiceChangerEngine: VoiceChangerEngine,
    onFinish: () -> Unit
) {
    var showKeypad by remember { mutableStateOf(false) }
    var dtmfDigits by remember { mutableStateOf("") }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showQuickSmsSheet by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }

    LaunchedEffect(callState.state, callState.connectTimeMillis) {
        if (callState.state == CallUiState.ACTIVE && callState.connectTimeMillis > 0L) {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - callState.connectTimeMillis) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        } else {
            elapsedSec = 0L
        }
    }

    val pulse = rememberInfiniteTransition(label = "call_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ring_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A241D), InCallDeepBg, Color(0xFF060C0B))
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Status Strip (Preview indicator, SIM badge, Encryption badge)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (callState.isPreviewMode) {
                    Surface(
                        color = EncryptedShieldGold.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (isArabic) "وضع معاينة واجهة المكالمة" else "Call UI Preview Mode",
                            color = EncryptedShieldGold,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (callState.simSlotIndex != null) {
                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.SimCard, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (isArabic) {
                                        "شريحة ${ArabicTextUtils.formatDigits((callState.simSlotIndex + 1).toString(), useArabicNumerals)}"
                                    } else {
                                        "SIM ${callState.simSlotIndex + 1}"
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                    if (callState.isEncrypted) {
                        Surface(
                            color = EncryptedShieldGold.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = EncryptedShieldGold, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (isArabic) "اسم محمي بالتشفير" else "Encrypted Name",
                                    color = EncryptedShieldGold,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                if (callState.hasSecondaryCall) {
                    Surface(
                        color = InCallElevatedSurface,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = (if (isArabic) "قيد الانتظار: " else "On hold: ") + callState.secondaryCallName,
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            TextButton(onClick = { CallManager.swapCalls() }) {
                                Icon(Icons.Default.SwapCalls, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isArabic) "تبديل" else "Swap")
                            }
                            if (callState.canMergeCalls) {
                                TextButton(onClick = { CallManager.mergeCalls() }) {
                                    Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isArabic) "دمج" else "Merge")
                                }
                            }
                        }
                    }
                }
            }

            // Center Caller Avatar & Name
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 16.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(156.dp)) {
                    if (callState.state == CallUiState.RINGING || callState.state == CallUiState.DIALING) {
                        Box(
                            modifier = Modifier
                                .size(132.dp)
                                .scale(ringScale)
                                .clip(CircleShape)
                                .background(Color(0xFF0B6E4F).copy(alpha = 0.28f))
                        )
                    }
                    Surface(
                        color = Color(0xFF0F4C39),
                        shape = CircleShape,
                        modifier = Modifier.size(116.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = callState.displayName.trim().take(1).ifEmpty { "؟" },
                                style = MaterialTheme.typography.displayLarge,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = callState.displayName.ifBlank { callState.phoneNumber },
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = ArabicTextUtils.formatDigits(callState.phoneNumber, useArabicNumerals),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.72f)
                )

                Spacer(Modifier.height(10.dp))

                val statusLabel = when (callState.state) {
                    CallUiState.RINGING -> if (isArabic) "مكالمة واردة..." else "Incoming call..."
                    CallUiState.DIALING -> if (isArabic) "جارٍ الاتصال..." else "Calling..."
                    CallUiState.HOLDING -> if (isArabic) "المكالمة قيد الانتظار" else "Call on hold"
                    CallUiState.ACTIVE -> ArabicTextUtils.formatDuration(elapsedSec, useArabicNumerals)
                    else -> if (isArabic) "انتهت المكالمة" else "Call ended"
                }

                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (callState.state == CallUiState.ACTIVE) Color(0xFF6DD4AC) else Color.White.copy(alpha = 0.85f)
                )

                if (callState.activeVoicePreset != VoiceEffectPreset.NORMAL) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = Color(0xFF1F5D70).copy(alpha = 0.55f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.clickable { showVoiceSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = EncryptedShieldGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = (if (isArabic) "تغيير الصوت: " else "Voice: ") +
                                    if (isArabic) callState.activeVoicePreset.titleAr else callState.activeVoicePreset.titleEn,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // Bottom Controls Area
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (callState.state == CallUiState.RINGING) {
                    // Quick Decline with SMS chip
                    Surface(
                        color = Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .testTag("in_call_quick_sms")
                            .clickable { showQuickSmsSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Message, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isArabic) "رفض مع رسالة سريعة" else "Decline with message",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                color = CallEndCrimson,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(72.dp)
                                    .testTag("in_call_decline_button")
                                    .semantics { contentDescription = if (isArabic) "رفض المكالمة" else "Decline" }
                                    .clickable {
                                        CallManager.reject()
                                        if (callState.isPreviewMode) onFinish()
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(if (isArabic) "رفض" else "Decline", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                color = CallAcceptGreen,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(72.dp)
                                    .testTag("in_call_answer_button")
                                    .semantics { contentDescription = if (isArabic) "الرد على المكالمة" else "Answer" }
                                    .clickable { CallManager.answer() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(if (isArabic) "رد" else "Answer", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else {
                    // Active / Dialing / Holding Controls
                    AnimatedVisibility(visible = showKeypad) {
                        InCallDtmfPad(
                            entered = dtmfDigits,
                            useArabicNumerals = useArabicNumerals,
                            onDigit = { ch ->
                                dtmfDigits += ch
                                CallManager.playDtmf(ch)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        InCallControlButton(
                            icon = if (callState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            label = if (isArabic) "كتم" else "Mute",
                            active = callState.isMuted,
                            tag = "in_call_mute_button",
                            onClick = { CallManager.toggleMute() }
                        )
                        InCallControlButton(
                            icon = Icons.Default.Dialpad,
                            label = if (isArabic) "الأرقام" else "Keypad",
                            active = showKeypad,
                            tag = "in_call_keypad_button",
                            onClick = { showKeypad = !showKeypad }
                        )
                        InCallControlButton(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            label = if (isArabic) "السماعة" else "Speaker",
                            active = callState.audioRoute == AudioRouteOption.SPEAKER,
                            tag = "in_call_speaker_button",
                            onClick = {
                                val next = if (callState.audioRoute == AudioRouteOption.SPEAKER) {
                                    AudioRouteOption.EARPIECE
                                } else AudioRouteOption.SPEAKER
                                CallManager.setAudioRoute(next)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        InCallControlButton(
                            icon = if (callState.isOnHold) Icons.Default.PlayArrow else Icons.Default.Pause,
                            label = if (callState.isOnHold) {
                                if (isArabic) "استئناف" else "Resume"
                            } else {
                                if (isArabic) "انتظار" else "Hold"
                            },
                            active = callState.isOnHold,
                            tag = "in_call_hold_button",
                            onClick = { CallManager.toggleHold() }
                        )
                        InCallControlButton(
                            icon = Icons.Default.GraphicEq,
                            label = if (isArabic) "تغيير الصوت" else "Voice",
                            active = callState.activeVoicePreset != VoiceEffectPreset.NORMAL,
                            accentColor = EncryptedShieldGold,
                            tag = "in_call_voice_changer_button",
                            onClick = { showVoiceSheet = true }
                        )
                        InCallControlButton(
                            icon = Icons.Default.Search,
                            label = if (isArabic) "بحث ذكي" else "Search",
                            active = showSearchSheet,
                            tag = "in_call_search_button",
                            onClick = { showSearchSheet = true }
                        )
                    }

                    // End Call Button
                    Surface(
                        color = CallEndCrimson,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("in_call_end_button")
                            .semantics { contentDescription = if (isArabic) "إنهاء المكالمة" else "End call" }
                            .clickable {
                                CallManager.disconnect()
                                if (callState.isPreviewMode) onFinish()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                    }
                }
            }
        }
    }

    if (showVoiceSheet) {
        ModalBottomSheet(onDismissRequest = { showVoiceSheet = false }) {
            VoiceChangerSheetContent(
                selectedPreset = callState.activeVoicePreset,
                isArabic = isArabic,
                engine = voiceChangerEngine,
                onSelectPreset = { preset -> CallManager.setVoicePreset(preset) },
                onClose = { showVoiceSheet = false }
            )
        }
    }

    if (showSearchSheet) {
        var query by remember { mutableStateOf("") }
        val allContacts = remember { contactsProvider() }
        val filtered = remember(query, allContacts) {
            if (query.isBlank()) allContacts.take(15)
            else {
                val nq = ArabicTextUtils.normalizeForSearch(query)
                allContacts.filter {
                    ArabicTextUtils.normalizeForSearch(it.displayName).contains(nq) ||
                        it.phoneNumbers.any { p -> p.number.contains(query) }
                }.take(20)
            }
        }
        ModalBottomSheet(onDismissRequest = { showSearchSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (isArabic) "البحث الذكي داخل المكالمة" else "Smart In-Call Search",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isArabic) "ابحث عن اسم أو رقم..." else "Search name or number...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                if (filtered.isEmpty()) {
                    Text(
                        text = if (isArabic) "لا توجد نتائج مطابقة" else "No matching contacts",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(filtered, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        ArabicTextUtils.formatDigits(item.primaryPhone, useArabicNumerals),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (item.isEncrypted) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = EncryptedShieldGold, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showQuickSmsSheet) {
        val quickReplies = if (isArabic) {
            listOf(
                "لا أستطيع الرد الآن، سأتصل بك لاحقاً.",
                "أنا في اجتماع حالياً، أرسل لي رسالة.",
                "سأعاود الاتصال خلال دقائق."
            )
        } else {
            listOf(
                "Can't talk right now, I'll call you back.",
                "I'm in a meeting, please text me.",
                "Calling you back in a few minutes."
            )
        }
        ModalBottomSheet(onDismissRequest = { showQuickSmsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isArabic) "رفض مع رسالة سريعة" else "Decline with quick message",
                    style = MaterialTheme.typography.titleLarge
                )
                quickReplies.forEach { reply ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showQuickSmsSheet = false
                                CallManager.reject(withMessage = true, message = reply)
                                if (callState.isPreviewMode) onFinish()
                            }
                    ) {
                        Text(
                            text = reply,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun InCallControlButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    tag: String,
    accentColor: Color = Color(0xFF6DD4AC),
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            color = if (active) accentColor else InCallElevatedSurface,
            shape = CircleShape,
            modifier = Modifier
                .size(64.dp)
                .testTag(tag)
                .clickable(onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Color(0xFF0A1412) else Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            color = if (active) accentColor else Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelMedium,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun InCallDtmfPad(
    entered: String,
    useArabicNumerals: Boolean,
    onDigit: (Char) -> Unit
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf('*', '0', '#')
    )
    Surface(
        color = InCallElevatedSurface.copy(alpha = 0.92f),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = ArabicTextUtils.formatDigits(entered.ifEmpty { " " }, useArabicNumerals),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { digit ->
                        Surface(
                            color = Color.White.copy(alpha = 0.08f),
                            shape = CircleShape,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(54.dp)
                                .clickable { onDigit(digit) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = ArabicTextUtils.formatDigits(digit.toString(), useArabicNumerals),
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
