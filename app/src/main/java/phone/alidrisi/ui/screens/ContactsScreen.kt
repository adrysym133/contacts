package phone.alidrisi.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.data.local.CustomGroupEntity
import phone.alidrisi.data.local.UserSettings
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.data.model.DevicePermissionStatus
import phone.alidrisi.ui.components.ContactAvatar
import phone.alidrisi.ui.components.EmptyStateView
import phone.alidrisi.ui.components.EncryptedChip
import phone.alidrisi.ui.theme.EncryptedShieldGold

@Composable
fun ContactsScreen(
    contacts: List<ContactItem>,
    groups: List<CustomGroupEntity>,
    settings: UserSettings,
    permissionStatus: DevicePermissionStatus,
    onCall: (String) -> Unit,
    onOpenContact: (Long) -> Unit,
    onAddContact: () -> Unit,
    onAddGroup: (String) -> Unit,
    onRequestPermissions: () -> Unit
) {
    val isArabic = settings.isArabic
    val useArDigits = settings.useArabicNumerals

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, FAVORITES, ENCRYPTED, or group name
    var showAddGroupDialog by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }

    val filtered by remember(contacts, searchQuery, selectedFilter) {
        derivedStateOf {
            val base = when (selectedFilter) {
                "ALL" -> contacts
                "FAVORITES" -> contacts.filter { it.isFavorite }
                "ENCRYPTED" -> contacts.filter { it.isEncrypted }
                else -> contacts.filter { selectedFilter in it.groups }
            }
            if (searchQuery.isBlank()) base
            else {
                val nq = ArabicTextUtils.normalizeForSearch(searchQuery)
                val dq = ArabicTextUtils.toWesternDigits(searchQuery).filter { it.isDigit() }
                base.filter { c ->
                    ArabicTextUtils.normalizeForSearch(c.displayName).contains(nq) ||
                        c.organization.contains(searchQuery, ignoreCase = true) ||
                        (dq.isNotEmpty() && c.phoneNumbers.any {
                            ArabicTextUtils.normalizePhoneNumber(it.number).contains(dq)
                        })
                }
            }
        }
    }

    val groupedByLetter by remember(filtered) {
        derivedStateOf {
            filtered.groupBy { ArabicTextUtils.firstLetterSection(it.displayName) }
        }
    }

    val favorites by remember(contacts) {
        derivedStateOf { contacts.filter { it.isFavorite } }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddContact,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("contacts_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = if (isArabic) "إضافة جهة اتصال" else "Add contact")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (isArabic) "جهات الاتصال" else "Contacts",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isArabic) {
                            "${ArabicTextUtils.formatDigits(contacts.size.toString(), useArDigits)} جهة اتصال • ${
                                ArabicTextUtils.formatDigits(contacts.count { it.isEncrypted }.toString(), useArDigits)
                            } مشفّرة"
                        } else {
                            "${contacts.size} contacts • ${contacts.count { it.isEncrypted }} encrypted"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(if (isArabic) "ابحث بالاسم، الحرف العربي، أو الرقم..." else "Search name, Arabic letter, or number...")
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = if (isArabic) "مسح" else "Clear")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .testTag("contacts_search_input")
            )

            // Filter & Custom Groups Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == "ALL",
                        onClick = { selectedFilter = "ALL" },
                        label = { Text(if (isArabic) "الكل" else "All") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == "FAVORITES",
                        onClick = { selectedFilter = "FAVORITES" },
                        leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isArabic) "المفضلة" else "Favorites") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == "ENCRYPTED",
                        onClick = { selectedFilter = "ENCRYPTED" },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isArabic) "مشفّرة" else "Encrypted") }
                    )
                }
                items(groups, key = { it.name }) { grp ->
                    FilterChip(
                        selected = selectedFilter == grp.name,
                        onClick = { selectedFilter = grp.name },
                        label = { Text(grp.name) }
                    )
                }
                item {
                    AssistChip(
                        onClick = { showAddGroupDialog = true },
                        leadingIcon = { Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isArabic) "مجموعة" else "Group") }
                    )
                }
            }

            if (!permissionStatus.hasContactsRead) {
                EmptyStateView(
                    icon = Icons.Default.Contacts,
                    title = if (isArabic) "صلاحية جهات الاتصال مطلوبة" else "Contacts permission required",
                    subtitle = if (isArabic) {
                        "امنح التطبيق صلاحية الوصول لجهات الاتصال لإدارتها وتشفير أسمائها لحماية خصوصيتك."
                    } else {
                        "Grant contacts permission to manage and privacy-encrypt your contacts."
                    },
                    actionLabel = if (isArabic) "منح الصلاحية" else "Grant Permission",
                    onAction = onRequestPermissions,
                    modifier = Modifier.weight(1f)
                )
            } else if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Contacts,
                    title = if (isArabic) "لا توجد جهات اتصال مطابقة" else "No matching contacts",
                    subtitle = if (isArabic) "أضف جهة اتصال جديدة مع خيار تشفير الاسم تلقائياً." else "Add a new contact with optional name encryption.",
                    actionLabel = if (isArabic) "إضافة جهة اتصال" else "Add Contact",
                    onAction = onAddContact,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedFilter == "ALL" && searchQuery.isBlank() && favorites.isNotEmpty()) {
                        item(key = "fav_strip") {
                            Column(modifier = Modifier.padding(bottom = 6.dp)) {
                                Text(
                                    text = if (isArabic) "المفضلة" else "Favorites",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(favorites, key = { "fav_${it.id}" }) { fav ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(68.dp)
                                                .clickable { onOpenContact(fav.id) }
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

                    groupedByLetter.forEach { (letter, items) ->
                        item(key = "sec_$letter") {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 6.dp)
                            )
                        }
                        items(items, key = { it.id }) { contact ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = RoundedCornerShape(16.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenContact(contact.id) }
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
                                        size = 46.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = contact.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (contact.isFavorite) {
                                                Icon(
                                                    Icons.Default.Star,
                                                    contentDescription = null,
                                                    tint = EncryptedShieldGold,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            if (contact.isEncrypted) {
                                                EncryptedChip(isArabic)
                                            }
                                        }
                                        if (contact.primaryPhone.isNotBlank()) {
                                            Text(
                                                text = ArabicTextUtils.formatDigits(contact.primaryPhone, useArDigits),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (contact.primaryPhone.isNotBlank()) {
                                        IconButton(onClick = { onCall(contact.primaryPhone) }) {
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
        }
    }

    if (showAddGroupDialog) {
        AlertDialog(
            onDismissRequest = { showAddGroupDialog = false },
            title = { Text(if (isArabic) "مجموعة جديدة" else "New Group") },
            text = {
                OutlinedTextField(
                    value = newGroupName,
                    onValueChange = { newGroupName = it },
                    label = { Text(if (isArabic) "اسم المجموعة" else "Group name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newGroupName.isNotBlank()) {
                        onAddGroup(newGroupName)
                        newGroupName = ""
                    }
                    showAddGroupDialog = false
                }) {
                    Text(if (isArabic) "إضافة" else "Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddGroupDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}
