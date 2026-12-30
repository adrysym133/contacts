package phone.alidrisi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import phone.alidrisi.core.ContactNameCrypto
import phone.alidrisi.data.local.CustomGroupEntity
import phone.alidrisi.data.local.UserSettings
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.data.model.PhoneLabel
import phone.alidrisi.data.model.PhoneNumberEntry
import phone.alidrisi.ui.components.ContactAvatar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContactEditorScreen(
    existingContact: ContactItem?,
    initialNumber: String,
    availableGroups: List<CustomGroupEntity>,
    settings: UserSettings,
    onBack: () -> Unit,
    onSave: (
        contactId: Long?,
        name: String,
        phones: List<PhoneNumberEntry>,
        email: String,
        address: String,
        organization: String,
        notes: String,
        photoUri: String?,
        photoChanged: Boolean,
        isFavorite: Boolean,
        groups: Set<String>,
        encryptName: Boolean
    ) -> Unit
) {
    BackHandler { onBack() }
    val isArabic = settings.isArabic

    var name by remember { mutableStateOf(existingContact?.displayName.orEmpty()) }
    var email by remember { mutableStateOf(existingContact?.emails?.firstOrNull().orEmpty()) }
    var address by remember { mutableStateOf(existingContact?.address.orEmpty()) }
    var org by remember { mutableStateOf(existingContact?.organization.orEmpty()) }
    var notes by remember { mutableStateOf(existingContact?.notes.orEmpty()) }
    var photoUri by remember { mutableStateOf(existingContact?.photoUri) }
    var photoChanged by remember { mutableStateOf(false) }
    var isFavorite by remember { mutableStateOf(existingContact?.isFavorite ?: false) }
    var encryptName by remember { mutableStateOf(existingContact?.isEncrypted ?: settings.autoEncryptNewContacts) }
    var selectedGroups by remember { mutableStateOf(existingContact?.groups ?: emptySet()) }

    val phones = remember {
        mutableStateListOf<PhoneNumberEntry>().apply {
            if (existingContact != null && existingContact.phoneNumbers.isNotEmpty()) {
                addAll(existingContact.phoneNumbers)
            } else {
                add(PhoneNumberEntry(initialNumber, PhoneLabel.MOBILE, isPrimary = true))
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoUri = uri.toString()
            photoChanged = true
        }
    }

    val previewCipher = remember(name, encryptName) {
        if (encryptName && name.isNotBlank()) ContactNameCrypto.encryptName(name) else ""
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (existingContact == null) {
                            if (isArabic) "جهة اتصال جديدة" else "New Contact"
                        } else {
                            if (isArabic) "تعديل جهة الاتصال" else "Edit Contact"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isArabic) "رجوع" else "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            onSave(
                                existingContact?.id,
                                name,
                                phones.toList(),
                                email,
                                address,
                                org,
                                notes,
                                photoUri,
                                photoChanged,
                                isFavorite,
                                selectedGroups,
                                encryptName
                            )
                        },
                        enabled = name.isNotBlank() || phones.any { it.number.isNotBlank() },
                        modifier = Modifier.padding(end = 8.dp).testTag("editor_save_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "حفظ" else "Save")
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Photo Picker (Zero-permission Android Photo Picker)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            ) {
                ContactAvatar(
                    name = name.ifBlank { "؟" },
                    photoUri = photoUri,
                    showPhoto = true,
                    isEncrypted = encryptName,
                    size = 84.dp
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (isArabic) "اختيار صورة" else "Choose photo",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(if (isArabic) "الاسم الكامل" else "Full name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("editor_name_input")
            )

            // Encryption toggle with live long scrambled preview
            Surface(
                color = if (encryptName) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Column {
                                Text(
                                    text = if (isArabic) "حفظ الاسم مشفّراً للخصوصية" else "Save name encrypted",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (isArabic) {
                                        "يمنع واتساب وكاشفات الأرقام من معرفة الاسم الحقيقي"
                                    } else {
                                        "Hides real name from WhatsApp and caller ID scrapers"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = encryptName,
                            onCheckedChange = { encryptName = it },
                            modifier = Modifier.testTag("editor_encrypt_switch")
                        )
                    }
                    if (previewCipher.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = previewCipher.take(96) + "…",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }

            // Multiple Phone Numbers
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (isArabic) "أرقام الهاتف" else "Phone Numbers", style = MaterialTheme.typography.titleSmall)
                    phones.forEachIndexed { index, entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = entry.number,
                                    onValueChange = { phones[index] = entry.copy(number = it) },
                                    label = { Text(if (isArabic) "رقم ${index + 1}" else "Number ${index + 1}") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("editor_phone_input_$index")
                                )
                                if (phones.size > 1) {
                                    IconButton(onClick = { phones.removeAt(index) }) {
                                        Icon(Icons.Default.Delete, contentDescription = if (isArabic) "حذف رقم" else "Remove")
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PhoneLabel.entries.forEach { lbl ->
                                    FilterChip(
                                        selected = entry.label == lbl,
                                        onClick = { phones[index] = entry.copy(label = lbl) },
                                        label = { Text(if (isArabic) lbl.ar else lbl.en) }
                                    )
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = { phones.add(PhoneNumberEntry("", PhoneLabel.WORK)) },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isArabic) "إضافة رقم آخر" else "Add another number")
                    }
                }
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(if (isArabic) "البريد الإلكتروني" else "Email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = org,
                onValueChange = { org = it },
                label = { Text(if (isArabic) "الجهة / الشركة" else "Organization") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(if (isArabic) "العنوان" else "Address") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(if (isArabic) "ملاحظات" else "Notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            // Groups Assignment
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (isArabic) "المجموعات" else "Groups", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    availableGroups.forEach { grp ->
                        val selected = grp.name in selectedGroups
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedGroups = if (selected) selectedGroups - grp.name else selectedGroups + grp.name
                            },
                            label = { Text(grp.name) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(if (isArabic) "إضافة إلى المفضلة" else "Add to Favorites", style = MaterialTheme.typography.titleSmall)
                Switch(checked = isFavorite, onCheckedChange = { isFavorite = it })
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
