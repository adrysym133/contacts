package phone.alidrisi.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RingVolume
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.data.local.UserSettings
import phone.alidrisi.data.model.ContactSortOrder
import phone.alidrisi.data.model.DefaultSimPreference
import phone.alidrisi.data.model.DevicePermissionStatus
import phone.alidrisi.data.model.SimInfo
import phone.alidrisi.data.repository.AccountSummary
import phone.alidrisi.ui.components.SimBadge
import phone.alidrisi.ui.theme.AccentPalette
import phone.alidrisi.ui.theme.CallAcceptGreen
import phone.alidrisi.ui.theme.EncryptedShieldGold
import phone.alidrisi.ui.theme.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsSettingsScreen(
    settings: UserSettings,
    permissionStatus: DevicePermissionStatus,
    activeSims: List<SimInfo>,
    accounts: List<AccountSummary>,
    encryptedCount: Int,
    duplicatesCount: Int,
    blockedCount: Int,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onOpenEncryptionVault: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onPreviewIncomingCall: () -> Unit,
    onPreviewActiveCall: () -> Unit,
    onExportVcf: (Uri, Boolean) -> Unit,
    onImportVcf: (Uri) -> Unit,
    onShareVcf: () -> Unit,
    onExportBackupJson: (Uri, String) -> Unit,
    onImportBackupJson: (Uri, String) -> Unit
) {
    val context = LocalContext.current
    val isArabic = settings.isArabic
    val useArDigits = settings.useArabicNumerals

    var pendingBackupExportPass by remember { mutableStateOf("") }
    var pendingBackupImportPass by remember { mutableStateOf("") }
    var showBackupExportDialog by remember { mutableStateOf(false) }
    var showBackupImportDialog by remember { mutableStateOf(false) }
    var exportEncryptedVcf by remember { mutableStateOf(false) }

    val exportVcfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/x-vcard")
    ) { uri -> if (uri != null) onExportVcf(uri, exportEncryptedVcf) }

    val importVcfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportVcf(uri) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackupJson(uri, pendingBackupExportPass) }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBackupJson(uri, pendingBackupImportPass) }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            val title = uri?.let { RingtoneManager.getRingtone(context, it)?.getTitle(context) }.orEmpty()
            onUpdateSettings { it.copy(ringtoneUri = uri?.toString().orEmpty(), ringtoneTitle = title) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = if (isArabic) "الخصوصية والإعدادات" else "Privacy & Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Permissions & Default Dialer Health Card
        item {
            Surface(
                color = if (permissionStatus.allCoreGranted) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().clickable { onOpenPermissions() }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = if (permissionStatus.allCoreGranted) CallAcceptGreen else EncryptedShieldGold,
                        shape = CircleShape,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Color.White)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (permissionStatus.isDefaultDialer) {
                                if (isArabic) "دفتر هو تطبيق الهاتف الافتراضي" else "Daftar is your default dialer"
                            } else {
                                if (isArabic) "دور الهاتف الافتراضي غير مفعّل" else "Default dialer role needed"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isArabic) {
                                "الصلاحيات الممنوحة: ${ArabicTextUtils.formatDigits(permissionStatus.grantedCount.toString(), useArDigits)} / ${
                                    ArabicTextUtils.formatDigits(permissionStatus.totalCount.toString(), useArDigits)
                                } — اضغط للتوثيق والطلب"
                            } else {
                                "Permissions: ${permissionStatus.grantedCount}/${permissionStatus.totalCount} — Tap for docs"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!permissionStatus.isDefaultDialer) {
                        Button(onClick = onRequestDefaultDialer, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(if (isArabic) "تفعيل" else "Set")
                        }
                    }
                }
            }
        }

        // Privacy & Smart Tools Section
        item { SectionHeader(if (isArabic) "أدوات الخصوصية والمكالمات" else "Privacy & Smart Tools") }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    ToolRow(
                        icon = Icons.Default.Lock,
                        title = if (isArabic) "خزنة تشفير الأسماء" else "Name Encryption Vault",
                        subtitle = if (isArabic) "$encryptedCount اسم محمي ضد كاشفات الأرقام" else "$encryptedCount encrypted names",
                        tint = EncryptedShieldGold,
                        tag = "settings_encryption_vault",
                        onClick = onOpenEncryptionVault
                    )
                    ToolRow(
                        icon = Icons.Default.GraphicEq,
                        title = if (isArabic) "استوديو تغيير صوت المتصل" else "Voice Changer Studio",
                        subtitle = if (isArabic) "النبرة الحالية: ${settings.defaultVoicePreset.titleAr}" else "Preset: ${settings.defaultVoicePreset.titleEn}",
                        tint = MaterialTheme.colorScheme.tertiary,
                        tag = "settings_voice_studio",
                        onClick = onOpenVoiceStudio
                    )
                    ToolRow(
                        icon = Icons.Default.MergeType,
                        title = if (isArabic) "دمج الجهات المكررة" else "Merge Duplicates",
                        subtitle = if (isArabic) "$duplicatesCount مجموعة مكررة" else "$duplicatesCount clusters found",
                        tag = "settings_duplicates",
                        onClick = onOpenDuplicates
                    )
                    ToolRow(
                        icon = Icons.Default.Block,
                        title = if (isArabic) "الأرقام المحظورة" else "Blocked Numbers",
                        subtitle = if (isArabic) "$blockedCount رقم محظور" else "$blockedCount blocked",
                        tag = "settings_blocked",
                        onClick = onOpenBlocked
                    )
                }
            }
        }

        // Call Screen Live Preview
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (isArabic) "معاينة شاشات المكالمة" else "Preview Call Screens",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onPreviewIncomingCall, modifier = Modifier.weight(1f).testTag("preview_incoming_call_button")) {
                            Text(if (isArabic) "مكالمة واردة" else "Incoming")
                        }
                        OutlinedButton(onClick = onPreviewActiveCall, modifier = Modifier.weight(1f).testTag("preview_active_call_button")) {
                            Text(if (isArabic) "مكالمة جارية" else "Active Call")
                        }
                    }
                }
            }
        }

        // Dual SIM Settings
        item { SectionHeader(if (isArabic) "بطاقتا الاتصال (SIM / eSIM)" else "Dual SIM & eSIM") }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SimCard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(if (isArabic) "الشريحة الافتراضية للمكالمات" else "Default Calling SIM", style = MaterialTheme.typography.titleSmall)
                    }
                    if (activeSims.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            activeSims.forEach { sim ->
                                SimBadge(sim.slotIndex, sim.carrierName + if (sim.isEmbedded) " (eSIM)" else "", isArabic, useArDigits)
                            }
                        }
                    } else {
                        Text(
                            text = if (isArabic) "لم يتم اكتشاف شرائح نشطة حالياً (أو لم تُمنح صلاحية الهاتف)." else "No active SIMs detected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val options = listOf(
                            DefaultSimPreference.ASK_EVERY_TIME to (if (isArabic) "اسأل عند كل مكالمة" else "Ask every time"),
                            DefaultSimPreference.SIM_1 to (if (isArabic) "شريحة 1" else "SIM 1"),
                            DefaultSimPreference.SIM_2 to (if (isArabic) "شريحة 2" else "SIM 2")
                        )
                        options.forEach { (pref, label) ->
                            FilterChip(
                                selected = settings.defaultSim == pref,
                                onClick = { onUpdateSettings { it.copy(defaultSim = pref) } },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // Import / Export & Backup
        item { SectionHeader(if (isArabic) "الاستيراد والتصدير والنسخ الاحتياطي" else "Import, Export & Backup") }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                exportEncryptedVcf = false
                                exportVcfLauncher.launch("daftar_contacts.vcf")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "تصدير VCF" else "Export VCF")
                        }
                        OutlinedButton(
                            onClick = { importVcfLauncher.launch(arrayOf("text/x-vcard", "text/vcard", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "استيراد VCF" else "Import VCF")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showBackupExportDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "نسخة احتياطية" else "Backup")
                        }
                        OutlinedButton(
                            onClick = { showBackupImportDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isArabic) "استعادة" else "Restore")
                        }
                    }
                    OutlinedButton(onClick = onShareVcf, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "مشاركة ملف جهات الاتصال عبر التطبيقات" else "Share vCard via apps")
                    }
                    if (accounts.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(if (isArabic) "الحسابات المكتشفة (مثل Google)" else "Detected Accounts", style = MaterialTheme.typography.labelLarge)
                            }
                            accounts.forEach { acc ->
                                Text(
                                    text = "• ${acc.accountName} (${acc.count})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Appearance & Language
        item { SectionHeader(if (isArabic) "المظهر واللغة" else "Appearance & Language") }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(if (isArabic) "وضع المظهر" else "Theme Mode", style = MaterialTheme.typography.titleSmall)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.SYSTEM to (if (isArabic) "تلقائي (النظام)" else "System"),
                            ThemeMode.LIGHT to (if (isArabic) "فاتح" else "Light"),
                            ThemeMode.DARK to (if (isArabic) "داكن" else "Dark")
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text(if (isArabic) "لون التطبيق" else "Accent Color", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            AccentPalette.EMERALD to (if (isArabic) "زمردي" else "Emerald"),
                            AccentPalette.SAPPHIRE to (if (isArabic) "أزرق" else "Sapphire"),
                            AccentPalette.PLUM to (if (isArabic) "عنابي" else "Plum"),
                            AccentPalette.AMBER to (if (isArabic) "كهرماني" else "Amber")
                        ).forEach { (accent, label) ->
                            FilterChip(
                                selected = settings.accentPalette == accent,
                                onClick = { onUpdateSettings { it.copy(accentPalette = accent, dynamicColor = false) } },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingSwitchRow(
                            title = if (isArabic) "ألوان النظام التلقائية (Material You)" else "Dynamic system colors",
                            checked = settings.dynamicColor,
                            onChange = { v -> onUpdateSettings { it.copy(dynamicColor = v) } }
                        )
                    }

                    Column {
                        Text(
                            text = if (isArabic) "حجم الخط: ${(settings.fontScale * 100).toInt()}%" else "Font size: ${(settings.fontScale * 100).toInt()}%",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Slider(
                            value = settings.fontScale,
                            onValueChange = { v -> onUpdateSettings { it.copy(fontScale = v) } },
                            valueRange = 0.85f..1.3f
                        )
                    }

                    Text(if (isArabic) "ترتيب جهات الاتصال" else "Sort Contacts", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ContactSortOrder.FIRST_NAME to (if (isArabic) "الاسم الأول" else "First name"),
                            ContactSortOrder.LAST_NAME to (if (isArabic) "الاسم الأخير" else "Last name"),
                            ContactSortOrder.RECENT to (if (isArabic) "الأحدث" else "Recent")
                        ).forEach { (sort, label) ->
                            FilterChip(
                                selected = settings.sortOrder == sort,
                                onClick = { onUpdateSettings { it.copy(sortOrder = sort) } },
                                label = { Text(label) }
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = if (isArabic) "إظهار صور جهات الاتصال" else "Show contact photos",
                        checked = settings.showContactPhotos,
                        onChange = { v -> onUpdateSettings { it.copy(showContactPhotos = v) } }
                    )
                    SettingSwitchRow(
                        title = if (isArabic) "الأرقام العربية (٠١٢٣٤٥٦٧٨٩)" else "Eastern Arabic numerals (٠١٢٣)",
                        checked = settings.useArabicNumerals,
                        onChange = { v -> onUpdateSettings { it.copy(useArabicNumerals = v) } }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(if (isArabic) "لغة الواجهة" else "Language", style = MaterialTheme.typography.titleSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = settings.isArabic,
                                onClick = { onUpdateSettings { it.copy(isArabic = true) } },
                                label = { Text("العربية") }
                            )
                            FilterChip(
                                selected = !settings.isArabic,
                                onClick = { onUpdateSettings { it.copy(isArabic = false) } },
                                label = { Text("English") }
                            )
                        }
                    }
                }
            }
        }

        // Ringtone, Vibration & Missed Call Notification
        item { SectionHeader(if (isArabic) "الرنين وإشعارات المكالمات" else "Sound & Notifications") }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    if (settings.ringtoneUri.isNotBlank()) {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(settings.ringtoneUri))
                                    }
                                }
                                runCatching { ringtoneLauncher.launch(intent) }
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.RingVolume, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(if (isArabic) "نغمة الرنين" else "Ringtone", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    settings.ringtoneTitle.ifBlank { if (isArabic) "النغمة الافتراضية" else "Default" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                    SettingSwitchRow(
                        title = if (isArabic) "اهتزاز لوحة الاتصال" else "Dialpad haptic feedback",
                        checked = settings.dialpadVibrate,
                        onChange = { v -> onUpdateSettings { it.copy(dialpadVibrate = v) } }
                    )
                    SettingSwitchRow(
                        title = if (isArabic) "الاهتزاز عند الرنين" else "Vibrate on ring",
                        checked = settings.ringtoneVibrate,
                        onChange = { v -> onUpdateSettings { it.copy(ringtoneVibrate = v) } }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(if (isArabic) "تخصيص إشعار المكالمة الفائتة" else "Missed Call Notification", style = MaterialTheme.typography.titleSmall)
                    }
                    SettingSwitchRow(
                        title = if (isArabic) "تفعيل إشعار المكالمات الفائتة" else "Enable missed call alert",
                        checked = settings.missedCallNotifEnabled,
                        onChange = { v -> onUpdateSettings { it.copy(missedCallNotifEnabled = v) } }
                    )
                    SettingSwitchRow(
                        title = if (isArabic) "أولوية عالية للإشعار" else "High-priority alert",
                        checked = settings.missedCallHighPriority,
                        onChange = { v -> onUpdateSettings { it.copy(missedCallHighPriority = v) } }
                    )
                    SettingSwitchRow(
                        title = if (isArabic) "زر رسالة سريعة في الإشعار" else "Quick SMS reply button",
                        checked = settings.missedCallQuickReply,
                        onChange = { v -> onUpdateSettings { it.copy(missedCallQuickReply = v) } }
                    )
                }
            }
        }
    }

    if (showBackupExportDialog) {
        AlertDialog(
            onDismissRequest = { showBackupExportDialog = false },
            title = { Text(if (isArabic) "إنشاء نسخة احتياطية مشفّرة" else "Create Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isArabic) "أدخل كلمة مرور اختيارية لتشفير الأسماء داخل ملف النسخة الاحتياطية."
                        else "Optional passphrase to encrypt contact names inside the backup file.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pendingBackupExportPass,
                        onValueChange = { pendingBackupExportPass = it },
                        label = { Text(if (isArabic) "كلمة المرور (اختياري)" else "Passphrase (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showBackupExportDialog = false
                    exportBackupLauncher.launch("daftar_backup.json")
                }) {
                    Text(if (isArabic) "حفظ الملف" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupExportDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }

    if (showBackupImportDialog) {
        AlertDialog(
            onDismissRequest = { showBackupImportDialog = false },
            title = { Text(if (isArabic) "استعادة نسخة احتياطية" else "Restore Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isArabic) "إذا كانت النسخة محمية بكلمة مرور، أدخلها قبل اختيار الملف."
                        else "If encrypted, enter the passphrase before selecting the backup file.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pendingBackupImportPass,
                        onValueChange = { pendingBackupImportPass = it },
                        label = { Text(if (isArabic) "كلمة المرور (إن وجدت)" else "Passphrase (if any)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showBackupImportDialog = false
                    importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                }) {
                    Text(if (isArabic) "اختيار الملف" else "Choose File")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupImportDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
    )
}

@Composable
private fun ToolRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = tint.copy(alpha = 0.14f),
            shape = CircleShape,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
