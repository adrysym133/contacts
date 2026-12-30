package phone.alidrisi.ui.screens

import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.data.local.UserSettings
import phone.alidrisi.data.model.CallLogItem
import phone.alidrisi.data.model.CallType
import phone.alidrisi.data.model.DevicePermissionStatus
import phone.alidrisi.ui.components.ContactAvatar
import phone.alidrisi.ui.components.EmptyStateView
import phone.alidrisi.ui.components.EncryptedChip
import phone.alidrisi.ui.components.SimBadge
import phone.alidrisi.ui.theme.CallAcceptGreen
import phone.alidrisi.ui.theme.MissedCallRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class RecentsFilter { ALL, MISSED, INCOMING, OUTGOING, BLOCKED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentsScreen(
    callLogs: List<CallLogItem>,
    settings: UserSettings,
    permissionStatus: DevicePermissionStatus,
    onCall: (String) -> Unit,
    onAddContact: (String) -> Unit,
    onOpenContact: (Long) -> Unit,
    onBlockNumber: (String) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onClearAll: () -> Unit,
    onSaveNote: (Long, String, String) -> Unit,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    val isArabic = settings.isArabic
    val useArDigits = settings.useArabicNumerals

    var filter by remember { mutableStateOf(RecentsFilter.ALL) }
    var selectedLog by remember { mutableStateOf<CallLogItem?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filteredLogs by remember(callLogs, filter) {
        derivedStateOf {
            when (filter) {
                RecentsFilter.ALL -> callLogs
                RecentsFilter.MISSED -> callLogs.filter { it.type == CallType.MISSED || it.type == CallType.REJECTED }
                RecentsFilter.INCOMING -> callLogs.filter { it.type == CallType.INCOMING }
                RecentsFilter.OUTGOING -> callLogs.filter { it.type == CallType.OUTGOING }
                RecentsFilter.BLOCKED -> callLogs.filter { it.type == CallType.BLOCKED }
            }
        }
    }

    val grouped by remember(filteredLogs, isArabic) {
        derivedStateOf {
            val today = if (isArabic) "اليوم" else "Today"
            val yesterday = if (isArabic) "أمس" else "Yesterday"
            val older = if (isArabic) "سابقاً" else "Older"
            filteredLogs.groupBy { item ->
                when {
                    DateUtils.isToday(item.timestamp) -> today
                    DateUtils.isToday(item.timestamp + DateUtils.DAY_IN_MILLIS) -> yesterday
                    else -> older
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isArabic) "سجل المكالمات" else "Call Log",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (callLogs.isNotEmpty()) {
                IconButton(
                    onClick = { showClearDialog = true },
                    modifier = Modifier.testTag("recents_clear_button")
                ) {
                    Icon(
                        Icons.Default.DeleteSweep,
                        contentDescription = if (isArabic) "مسح السجل" else "Clear log",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            val chips = listOf(
                RecentsFilter.ALL to (if (isArabic) "الكل" else "All"),
                RecentsFilter.MISSED to (if (isArabic) "فائتة" else "Missed"),
                RecentsFilter.INCOMING to (if (isArabic) "واردة" else "Incoming"),
                RecentsFilter.OUTGOING to (if (isArabic) "صادرة" else "Outgoing"),
                RecentsFilter.BLOCKED to (if (isArabic) "محظورة" else "Blocked")
            )
            items(chips) { (f, label) ->
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text(label) },
                    modifier = Modifier.testTag("recents_filter_${f.name.lowercase()}")
                )
            }
        }

        if (!permissionStatus.hasCallLogRead) {
            EmptyStateView(
                icon = Icons.Default.History,
                title = if (isArabic) "صلاحية سجل المكالمات مطلوبة" else "Call Log permission needed",
                subtitle = if (isArabic) {
                    "اسمح لـ «دفتر» بقراءة سجل المكالمات لعرض المكالمات الصادرة والواردة والفائتة مع شريحتي الاتصال."
                } else {
                    "Allow Daftar to read your call history to show incoming, outgoing, and missed calls."
                },
                actionLabel = if (isArabic) "منح الصلاحية" else "Grant Permission",
                onAction = onRequestPermissions,
                modifier = Modifier.weight(1f)
            )
        } else if (filteredLogs.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.History,
                title = if (isArabic) "لا توجد مكالمات بعد" else "No calls yet",
                subtitle = if (isArabic) "ستظهر مكالماتك هنا بمجرد إجراء أو استقبال أي اتصال." else "Your call history will appear here.",
                modifier = Modifier.weight(1f)
            )
        } else {
            val timeFormat = remember(isArabic) {
                SimpleDateFormat("hh:mm a", if (isArabic) Locale("ar") else Locale.ENGLISH)
            }
            val dateFormat = remember(isArabic) {
                SimpleDateFormat("d MMM", if (isArabic) Locale("ar") else Locale.ENGLISH)
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                grouped.forEach { (section, items) ->
                    item(key = "header_$section") {
                        Text(
                            text = section,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
                        )
                    }
                    items(items, key = { it.id }) { item ->
                        val isMissed = item.type == CallType.MISSED || item.type == CallType.REJECTED
                        val typeIcon = when (item.type) {
                            CallType.INCOMING -> Icons.AutoMirrored.Filled.CallReceived
                            CallType.OUTGOING -> Icons.AutoMirrored.Filled.CallMade
                            CallType.MISSED, CallType.REJECTED -> Icons.AutoMirrored.Filled.CallMissed
                            CallType.BLOCKED -> Icons.Default.Block
                        }
                        val typeTint = when (item.type) {
                            CallType.INCOMING -> CallAcceptGreen
                            CallType.OUTGOING -> MaterialTheme.colorScheme.primary
                            CallType.MISSED, CallType.REJECTED, CallType.BLOCKED -> MissedCallRed
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(16.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedLog = item }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ContactAvatar(
                                    name = item.displayName,
                                    photoUri = item.photoUri,
                                    showPhoto = settings.showContactPhotos,
                                    isEncrypted = item.isEncrypted,
                                    size = 44.dp
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = ArabicTextUtils.formatDigits(item.displayName, useArDigits),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isMissed) MissedCallRed else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (item.isEncrypted) EncryptedChip(isArabic)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(typeIcon, contentDescription = null, tint = typeTint, modifier = Modifier.size(14.dp))
                                        val timeLabel = if (DateUtils.isToday(item.timestamp)) {
                                            timeFormat.format(Date(item.timestamp))
                                        } else {
                                            "${dateFormat.format(Date(item.timestamp))} • ${timeFormat.format(Date(item.timestamp))}"
                                        }
                                        Text(
                                            text = ArabicTextUtils.formatDigits(timeLabel, useArDigits),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (item.durationSeconds > 0) {
                                            Text(
                                                text = "• ${ArabicTextUtils.formatDuration(item.durationSeconds, useArDigits)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (item.simSlotIndex != null) {
                                            SimBadge(item.simSlotIndex, item.simCarrierName.orEmpty(), isArabic, useArDigits)
                                        }
                                        if (item.note.isNotBlank()) {
                                            Text(
                                                text = item.note,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = { onCall(item.number) }) {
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
            }
        }
    }

    selectedLog?.let { entry ->
        var noteText by remember(entry.id) { mutableStateOf(entry.note) }
        ModalBottomSheet(onDismissRequest = { selectedLog = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ContactAvatar(
                        name = entry.displayName,
                        photoUri = entry.photoUri,
                        showPhoto = settings.showContactPhotos,
                        isEncrypted = entry.isEncrypted,
                        size = 54.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.displayName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            ArabicTextUtils.formatDigits(entry.number, useArDigits),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            selectedLog = null
                            onCall(entry.number)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "اتصال" else "Call")
                    }
                    OutlinedButton(
                        onClick = {
                            val sms = Intent(Intent.ACTION_VIEW, Uri.fromParts("sms", entry.number, null))
                            runCatching { context.startActivity(sms) }
                            selectedLog = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Message, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "رسالة" else "SMS")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (entry.contactId != null) {
                        OutlinedButton(
                            onClick = {
                                val cid = entry.contactId
                                selectedLog = null
                                onOpenContact(cid)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isArabic) "فتح جهة الاتصال" else "Open Contact")
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                val num = entry.number
                                selectedLog = null
                                onAddContact(num)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "حفظ كجهة اتصال" else "Save Contact")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onBlockNumber(entry.number)
                            selectedLog = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "حظر الرقم" else "Block")
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text(if (isArabic) "ملاحظة على هذه المكالمة" else "Call note") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = {
                            onDeleteEntry(entry.id)
                            selectedLog = null
                        }
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MissedCallRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "حذف السجل" else "Delete", color = MissedCallRed)
                    }
                    Button(onClick = {
                        onSaveNote(entry.id, entry.number, noteText)
                        selectedLog = null
                    }) {
                        Text(if (isArabic) "حفظ الملاحظة" else "Save Note")
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(if (isArabic) "مسح سجل المكالمات" else "Clear call log") },
            text = { Text(if (isArabic) "هل أنت متأكد من حذف جميع سجلات المكالمات؟" else "Delete all call log entries?") },
            confirmButton = {
                TextButton(onClick = {
                    showClearDialog = false
                    onClearAll()
                }) {
                    Text(if (isArabic) "مسح" else "Clear", color = MissedCallRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}
