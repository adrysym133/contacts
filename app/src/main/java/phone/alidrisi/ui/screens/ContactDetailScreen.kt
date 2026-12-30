package phone.alidrisi.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.data.local.UserSettings
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.ui.components.ContactAvatar
import phone.alidrisi.ui.components.EncryptedChip
import phone.alidrisi.ui.theme.EncryptedShieldGold
import phone.alidrisi.ui.theme.MissedCallRed

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContactDetailScreen(
    contact: ContactItem,
    settings: UserSettings,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleEncryption: () -> Unit,
    onShare: () -> Unit,
    onBlock: (String) -> Unit,
    onDelete: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val isArabic = settings.isArabic
    val useArDigits = settings.useArabicNumerals
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isArabic) "تفاصيل جهة الاتصال" else "Contact Details") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isArabic) "رجوع" else "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("detail_fav_button")) {
                        Icon(
                            imageVector = if (contact.isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (isArabic) "مفضلة" else "Favorite",
                            tint = if (contact.isFavorite) EncryptedShieldGold else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("detail_edit_button")) {
                        Icon(Icons.Default.Edit, contentDescription = if (isArabic) "تعديل" else "Edit")
                    }
                    IconButton(onClick = onShare, modifier = Modifier.testTag("detail_share_button")) {
                        Icon(Icons.Default.Share, contentDescription = if (isArabic) "مشاركة" else "Share")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ContactAvatar(
                name = contact.displayName,
                photoUri = contact.photoUri,
                showPhoto = settings.showContactPhotos,
                isEncrypted = contact.isEncrypted,
                size = 96.dp
            )

            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )

            if (contact.isEncrypted) {
                EncryptedChip(isArabic)
            }

            if (contact.groups.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    contact.groups.forEach { grp ->
                        AssistChip(onClick = {}, label = { Text(grp) })
                    }
                }
            }

            // Primary actions row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onCall(contact.primaryPhone) },
                    enabled = contact.primaryPhone.isNotBlank(),
                    modifier = Modifier.weight(1f).testTag("detail_call_button")
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "اتصال" else "Call")
                }
                FilledTonalButton(
                    onClick = {
                        if (contact.primaryPhone.isNotBlank()) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.fromParts("sms", contact.primaryPhone, null)))
                            }
                        }
                    },
                    enabled = contact.primaryPhone.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Message, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "رسالة" else "SMS")
                }
            }

            // Privacy Name Encryption Card
            Surface(
                color = if (contact.isEncrypted) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (contact.isEncrypted) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = if (isArabic) "تشفير الاسم ضد كاشفات الأرقام" else "Privacy Name Encryption",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (contact.isEncrypted) {
                                        if (isArabic) "تراه التطبيقات الأخرى كنص طويل غير مفهوم" else "External apps see a long scrambled string"
                                    } else {
                                        if (isArabic) "الاسم ظاهر حالياً لجميع التطبيقات" else "Name currently readable by other apps"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = contact.isEncrypted,
                            onCheckedChange = { onToggleEncryption() },
                            modifier = Modifier.testTag("detail_encryption_switch")
                        )
                    }
                    if (contact.isEncrypted) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (isArabic) "ما يظهر في واتساب والتطبيقات الأخرى:" else "What external apps see:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = contact.rawSystemName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }

            // Phone Numbers
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (isArabic) "أرقام الهاتف" else "Phone Numbers", style = MaterialTheme.typography.titleSmall)
                    contact.phoneNumbers.forEach { phone ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ArabicTextUtils.formatDigits(phone.number, useArDigits),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (isArabic) phone.label.ar else phone.label.en,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(onClick = { onBlock(phone.number) }) {
                                    Icon(Icons.Default.Block, contentDescription = if (isArabic) "حظر" else "Block", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onCall(phone.number) }) {
                                    Icon(Icons.Default.Call, contentDescription = if (isArabic) "اتصال" else "Call", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            // Additional Info Card
            if (contact.emails.isNotEmpty() || contact.organization.isNotBlank() || contact.address.isNotBlank() || contact.notes.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        contact.emails.forEach { email ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(email, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        if (contact.organization.isNotBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(contact.organization, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        if (contact.address.isNotBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(contact.address, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        if (contact.notes.isNotBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Default.Note, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(contact.notes, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }

            // Delete action
            TextButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.testTag("detail_delete_button")
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MissedCallRed, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isArabic) "حذف جهة الاتصال" else "Delete Contact", color = MissedCallRed)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(if (isArabic) "حذف جهة الاتصال" else "Delete contact") },
            text = { Text(if (isArabic) "هل تريد حذف «${contact.displayName}» نهائياً؟" else "Permanently delete ${contact.displayName}?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) {
                    Text(if (isArabic) "حذف" else "Delete", color = MissedCallRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}
