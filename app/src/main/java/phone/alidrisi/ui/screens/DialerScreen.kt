package phone.alidrisi.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.data.local.UserSettings
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.data.model.DefaultSimPreference
import phone.alidrisi.data.model.DevicePermissionStatus
import phone.alidrisi.data.model.SimInfo
import phone.alidrisi.ui.components.ContactAvatar
import phone.alidrisi.ui.components.SimBadge
import phone.alidrisi.ui.theme.CallAcceptGreen
import phone.alidrisi.ui.theme.Sim1Blue
import phone.alidrisi.ui.theme.Sim2Gold

private data class DialKey(val digit: String, val letters: String, val subAr: String)

private val dialKeys = listOf(
    listOf(
        DialKey("1", "∞", ""),
        DialKey("2", "ABC", "ب ت ث"),
        DialKey("3", "DEF", "ا")
    ),
    listOf(
        DialKey("4", "GHI", "س ش ص ض"),
        DialKey("5", "JKL", "د ذ ر ز"),
        DialKey("6", "MNO", "ج ح خ")
    ),
    listOf(
        DialKey("7", "PQRS", "ن ه و ي"),
        DialKey("8", "TUV", "ف ق ك ل م"),
        DialKey("9", "WXYZ", "ط ظ ع غ")
    ),
    listOf(
        DialKey("*", "", ""),
        DialKey("0", "+", ""),
        DialKey("#", "", "")
    )
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialerScreen(
    dialedNumber: String,
    contacts: List<ContactItem>,
    activeSims: List<SimInfo>,
    settings: UserSettings,
    permissionStatus: DevicePermissionStatus,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onSetNumber: (String) -> Unit,
    onCall: (String, SimInfo?) -> Unit,
    onAddContact: (String) -> Unit,
    onOpenContact: (Long) -> Unit,
    onRequestDefaultDialer: () -> Unit
) {
    val context = LocalContext.current
    val isArabic = settings.isArabic
    val useArDigits = settings.useArabicNumerals

    val matchingContacts by remember(dialedNumber, contacts) {
        derivedStateOf {
            if (dialedNumber.isBlank()) emptyList()
            else {
                val clean = ArabicTextUtils.toWesternDigits(dialedNumber)
                contacts.filter { c ->
                    c.phoneNumbers.any { p ->
                        ArabicTextUtils.normalizePhoneNumber(p.number).contains(clean.filter { it.isDigit() })
                    } || ArabicTextUtils.toT9Digits(c.displayName).contains(clean)
                }.take(8)
            }
        }
    }

    val favorites by remember(contacts) {
        derivedStateOf { contacts.filter { it.isFavorite }.take(10) }
    }

    fun vibrateTap() {
        if (!settings.dialpadVibrate) return
        try {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(18)
            }
        } catch (_: Throwable) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Header + Default Dialer Banner + Matching Results
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (isArabic) "دفتر • الهاتف" else "Daftar • Phone",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (activeSims.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            activeSims.forEach { sim ->
                                SimBadge(sim.slotIndex, sim.carrierName, isArabic, useArDigits)
                            }
                        }
                    }
                }
                if (dialedNumber.isNotBlank()) {
                    FilledTonalButton(
                        onClick = { onAddContact(dialedNumber) },
                        modifier = Modifier.testTag("dialer_add_contact_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "حفظ" else "Save", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val text = cb?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                            val filtered = ArabicTextUtils.toWesternDigits(text).filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
                            if (filtered.isNotEmpty()) onSetNumber(filtered)
                        },
                        modifier = Modifier.testTag("dialer_paste_button")
                    ) {
                        Icon(
                            Icons.Default.ContentPaste,
                            contentDescription = if (isArabic) "لصق رقم" else "Paste number",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Default Dialer Role Nudge (compact, non-blocking)
            AnimatedVisibility(visible = !permissionStatus.isDefaultDialer && dialedNumber.isBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "تعيين دفتر كتطبيق اتصال افتراضي" else "Set Daftar as default dialer",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (isArabic) "لتشغيل شاشة المكالمات وتشفير المتصل" else "Required for full call screen & privacy",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Button(
                            onClick = onRequestDefaultDialer,
                            modifier = Modifier.testTag("dialer_set_default_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(if (isArabic) "تفعيل" else "Enable", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Suggestions or Speed-Dial Favorites
            if (dialedNumber.isNotBlank() && matchingContacts.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(matchingContacts, key = { it.id }) { contact ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCall(contact.primaryPhone, null) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ContactAvatar(
                                    name = contact.displayName,
                                    photoUri = contact.photoUri,
                                    showPhoto = settings.showContactPhotos,
                                    isEncrypted = contact.isEncrypted,
                                    size = 40.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ArabicTextUtils.formatDigits(contact.primaryPhone, useArDigits),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onOpenContact(contact.id) }) {
                                    Icon(
                                        Icons.Default.Call,
                                        contentDescription = if (isArabic) "اتصال" else "Call",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (favorites.isNotEmpty() && dialedNumber.isBlank()) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = if (isArabic) "الاتصال السريع" else "Speed Dial",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(favorites, key = { it.id }) { fav ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onCall(fav.primaryPhone, null) }
                                    .padding(vertical = 4.dp)
                            ) {
                                ContactAvatar(
                                    name = fav.displayName,
                                    photoUri = fav.photoUri,
                                    showPhoto = settings.showContactPhotos,
                                    isEncrypted = fav.isEncrypted,
                                    size = 50.dp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = fav.displayName.substringBefore(' '),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Number Display Strip (always LTR so phone numbers read naturally)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = if (dialedNumber.isEmpty()) {
                                if (isArabic) "أدخل الرقم" else "Enter number"
                            } else {
                                ArabicTextUtils.formatDigits(dialedNumber, useArDigits)
                            },
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = when {
                                    dialedNumber.length > 14 -> 22.sp
                                    dialedNumber.length > 10 -> 26.sp
                                    else -> 32.sp
                                },
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (dialedNumber.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).testTag("dialer_number_display")
                        )
                    }
                    if (dialedNumber.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = { vibrateTap(); onBackspace() },
                                    onLongClick = { vibrateTap(); onClear() }
                                )
                                .testTag("dialer_backspace_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = if (isArabic) "حذف رقم" else "Backspace",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Dialpad Grid always ordered LTR (1-2-3, 4-5-6, 7-8-9, *-0-#) for universal muscle memory
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    dialKeys.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { key ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(62.dp)
                                        .testTag("dial_key_${key.digit}")
                                        .combinedClickable(
                                            onClick = {
                                                vibrateTap()
                                                onDigit(key.digit)
                                            },
                                            onLongClick = {
                                                if (key.digit == "0") {
                                                    vibrateTap()
                                                    onDigit("+")
                                                }
                                            }
                                        )
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = ArabicTextUtils.formatDigits(key.digit, useArDigits),
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (key.letters.isNotEmpty() || key.subAr.isNotEmpty()) {
                                            Text(
                                                text = if (isArabic && key.subAr.isNotEmpty()) key.subAr else key.letters,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Dual-SIM Direct Call Buttons OR Single Big Emerald Call Button
            if (activeSims.size >= 2 && settings.defaultSim == DefaultSimPreference.ASK_EVERY_TIME) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    activeSims.take(2).forEach { sim ->
                        val bg = if (sim.slotIndex == 0) Sim1Blue else Sim2Gold
                        Button(
                            onClick = { onCall(dialedNumber, sim) },
                            colors = ButtonDefaults.buttonColors(containerColor = bg),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("dialer_call_sim_${sim.slotIndex + 1}")
                        ) {
                            Icon(Icons.Default.SimCard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = (if (isArabic) "شريحة ${sim.slotIndex + 1}" else "SIM ${sim.slotIndex + 1}") +
                                    if (sim.carrierName.isNotBlank()) " • ${sim.carrierName}" else "",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            } else {
                Surface(
                    color = CallAcceptGreen,
                    shape = RoundedCornerShape(50),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .width(180.dp)
                        .height(58.dp)
                        .testTag("dialer_call_button")
                        .semantics { contentDescription = if (isArabic) "اتصال" else "Call" }
                        .clickable { onCall(dialedNumber, null) }
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isArabic) "اتصال" else "Call",
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
