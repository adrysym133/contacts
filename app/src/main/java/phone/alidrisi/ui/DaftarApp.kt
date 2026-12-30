package phone.alidrisi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phone.alidrisi.data.model.CallUiState
import phone.alidrisi.telecom.CallManager
import phone.alidrisi.telecom.InCallScreen
import phone.alidrisi.ui.components.SimPickerSheet
import phone.alidrisi.ui.screens.BlockedNumbersScreen
import phone.alidrisi.ui.screens.ContactDetailScreen
import phone.alidrisi.ui.screens.ContactEditorScreen
import phone.alidrisi.ui.screens.ContactsScreen
import phone.alidrisi.ui.screens.DialerScreen
import phone.alidrisi.ui.screens.DuplicateMergerScreen
import phone.alidrisi.ui.screens.EncryptionVaultScreen
import phone.alidrisi.ui.screens.PermissionsGuideScreen
import phone.alidrisi.ui.screens.RecentsScreen
import phone.alidrisi.ui.screens.ToolsSettingsScreen
import phone.alidrisi.ui.screens.VoiceChangerSheetContent
import phone.alidrisi.viewmodel.AppSubScreen
import phone.alidrisi.viewmodel.DaftarViewModel
import phone.alidrisi.viewmodel.MainTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaftarApp(
    viewModel: DaftarViewModel,
    onRequestPermissions: () -> Unit,
    onRequestDefaultDialer: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val activeSims by viewModel.activeSims.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val groups by viewModel.customGroups.collectAsStateWithLifecycle()
    val blocked by viewModel.blockedNumbers.collectAsStateWithLifecycle()
    val duplicates by viewModel.duplicates.collectAsStateWithLifecycle()
    val accounts by viewModel.accountsSummary.collectAsStateWithLifecycle()
    val dialedNumber by viewModel.dialedNumber.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val subScreen by viewModel.subScreen.collectAsStateWithLifecycle()
    val pendingCallNumber by viewModel.pendingCallNumber.collectAsStateWithLifecycle()
    val callState by CallManager.callState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val isArabic = settings.isArabic

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Full-screen preview overlay if user taps Preview Incoming / Active Call
    if (callState.isPreviewMode && callState.state != CallUiState.IDLE) {
        BackHandler { CallManager.endPreview() }
        InCallScreen(
            callState = callState,
            isArabic = isArabic,
            useArabicNumerals = settings.useArabicNumerals,
            contactsProvider = { contacts },
            voiceChangerEngine = viewModel.voiceChangerEngine,
            onFinish = { CallManager.endPreview() }
        )
        return
    }

    // Sub-screens
    when (val screen = subScreen) {
        is AppSubScreen.ContactDetail -> {
            val contact = contacts.firstOrNull { it.id == screen.contactId }
            if (contact != null) {
                ContactDetailScreen(
                    contact = contact,
                    settings = settings,
                    onBack = { viewModel.popSubScreen() },
                    onCall = { num -> viewModel.initiateCall(num) },
                    onEdit = { viewModel.openSubScreen(AppSubScreen.ContactEditor(contact.id)) },
                    onToggleFavorite = { viewModel.toggleFavorite(contact) },
                    onToggleEncryption = { viewModel.toggleContactEncryption(contact) },
                    onShare = { viewModel.shareSingleContact(contact) },
                    onBlock = { num -> viewModel.blockNumber(num) },
                    onDelete = { viewModel.deleteContact(contact) { viewModel.popSubScreen() } }
                )
                return
            } else {
                viewModel.popSubScreen()
            }
        }
        is AppSubScreen.ContactEditor -> {
            val existing = screen.contactId?.let { id -> contacts.firstOrNull { it.id == id } }
            ContactEditorScreen(
                existingContact = existing,
                initialNumber = screen.initialNumber,
                availableGroups = groups,
                settings = settings,
                onBack = { viewModel.popSubScreen() },
                onSave = { cid, name, phones, email, address, org, notes, photoUri, photoChanged, isFav, grp, enc ->
                    viewModel.saveContact(cid, name, phones, email, address, org, notes, photoUri, photoChanged, isFav, grp, enc) { ok ->
                        if (ok) viewModel.popSubScreen()
                    }
                }
            )
            return
        }
        AppSubScreen.EncryptionVault -> {
            EncryptionVaultScreen(
                contacts = contacts,
                settings = settings,
                onBack = { viewModel.popSubScreen() },
                onToggleAutoEncrypt = { v -> viewModel.updateSettings { it.copy(autoEncryptNewContacts = v) } },
                onBulkEncrypt = { enc -> viewModel.bulkEncryptAll(enc) }
            )
            return
        }
        AppSubScreen.DuplicateMerger -> {
            DuplicateMergerScreen(
                clusters = duplicates,
                settings = settings,
                onBack = { viewModel.popSubScreen() },
                onMerge = { cluster -> viewModel.mergeDuplicate(cluster) }
            )
            return
        }
        AppSubScreen.BlockedNumbers -> {
            BlockedNumbersScreen(
                blocked = blocked,
                settings = settings,
                onBack = { viewModel.popSubScreen() },
                onBlock = { num, reason -> viewModel.blockNumber(num, reason) },
                onUnblock = { norm -> viewModel.unblockNumber(norm) }
            )
            return
        }
        AppSubScreen.PermissionsGuide -> {
            PermissionsGuideScreen(
                status = permissionStatus,
                settings = settings,
                onBack = { viewModel.popSubScreen() },
                onRequestAll = onRequestPermissions,
                onRequestDefaultDialer = onRequestDefaultDialer
            )
            return
        }
        AppSubScreen.VoiceStudio -> {
            BackHandler {
                viewModel.voiceChangerEngine.stopAll()
                viewModel.popSubScreen()
            }
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(if (isArabic) "استوديو تغيير الصوت" else "Voice Changer Studio") },
                        navigationIcon = {
                            IconButton(onClick = {
                                viewModel.voiceChangerEngine.stopAll()
                                viewModel.popSubScreen()
                            }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isArabic) "رجوع" else "Back")
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                ) {
                    VoiceChangerSheetContent(
                        selectedPreset = settings.defaultVoicePreset,
                        isArabic = isArabic,
                        engine = viewModel.voiceChangerEngine,
                        onSelectPreset = { preset ->
                            viewModel.updateSettings { it.copy(defaultVoicePreset = preset) }
                            CallManager.setVoicePreset(preset)
                        }
                    )
                }
            }
            return
        }
        AppSubScreen.None -> Unit
    }

    val navItems = listOf(
        Triple(MainTab.DIALER, if (isArabic) "الهاتف" else "Phone", Icons.Filled.Dialpad to Icons.Outlined.Dialpad),
        Triple(MainTab.RECENTS, if (isArabic) "السجل" else "Recents", Icons.Filled.History to Icons.Outlined.History),
        Triple(MainTab.CONTACTS, if (isArabic) "جهات الاتصال" else "Contacts", Icons.Filled.Contacts to Icons.Outlined.Contacts),
        Triple(MainTab.TOOLS, if (isArabic) "الإعدادات" else "Settings", Icons.Filled.Settings to Icons.Outlined.Settings)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(if (selected) icons.first else icons.second, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(if (selected) icons.first else icons.second, contentDescription = label) },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                        when (selectedTab) {
                            MainTab.DIALER -> DialerScreen(
                                dialedNumber = dialedNumber,
                                contacts = contacts,
                                activeSims = activeSims,
                                settings = settings,
                                permissionStatus = permissionStatus,
                                onDigit = viewModel::appendDialDigit,
                                onBackspace = viewModel::backspaceDialDigit,
                                onClear = viewModel::clearDialNumber,
                                onSetNumber = viewModel::updateDialedNumber,
                                onCall = { num, sim -> viewModel.initiateCall(num, sim) },
                                onAddContact = { num -> viewModel.openSubScreen(AppSubScreen.ContactEditor(null, num)) },
                                onOpenContact = { id -> viewModel.openSubScreen(AppSubScreen.ContactDetail(id)) },
                                onRequestDefaultDialer = onRequestDefaultDialer
                            )
                            MainTab.RECENTS -> RecentsScreen(
                                callLogs = callLogs,
                                settings = settings,
                                permissionStatus = permissionStatus,
                                onCall = { num -> viewModel.initiateCall(num) },
                                onAddContact = { num -> viewModel.openSubScreen(AppSubScreen.ContactEditor(null, num)) },
                                onOpenContact = { id -> viewModel.openSubScreen(AppSubScreen.ContactDetail(id)) },
                                onBlockNumber = { num -> viewModel.blockNumber(num) },
                                onDeleteEntry = viewModel::deleteCallLog,
                                onClearAll = viewModel::clearAllCallLogs,
                                onSaveNote = viewModel::saveCallNote,
                                onRequestPermissions = onRequestPermissions
                            )
                            MainTab.CONTACTS -> ContactsScreen(
                                contacts = contacts,
                                groups = groups,
                                settings = settings,
                                permissionStatus = permissionStatus,
                                onCall = { num -> viewModel.initiateCall(num) },
                                onOpenContact = { id -> viewModel.openSubScreen(AppSubScreen.ContactDetail(id)) },
                                onAddContact = { viewModel.openSubScreen(AppSubScreen.ContactEditor(null, "")) },
                                onAddGroup = viewModel::addCustomGroup,
                                onRequestPermissions = onRequestPermissions
                            )
                            MainTab.TOOLS -> ToolsSettingsScreen(
                                settings = settings,
                                permissionStatus = permissionStatus,
                                activeSims = activeSims,
                                accounts = accounts,
                                encryptedCount = contacts.count { it.isEncrypted },
                                duplicatesCount = duplicates.size,
                                blockedCount = blocked.size,
                                onUpdateSettings = viewModel::updateSettings,
                                onOpenEncryptionVault = { viewModel.openSubScreen(AppSubScreen.EncryptionVault) },
                                onOpenDuplicates = { viewModel.openSubScreen(AppSubScreen.DuplicateMerger) },
                                onOpenBlocked = { viewModel.openSubScreen(AppSubScreen.BlockedNumbers) },
                                onOpenPermissions = { viewModel.openSubScreen(AppSubScreen.PermissionsGuide) },
                                onOpenVoiceStudio = { viewModel.openSubScreen(AppSubScreen.VoiceStudio) },
                                onRequestDefaultDialer = onRequestDefaultDialer,
                                onPreviewIncomingCall = { viewModel.startCallPreview(incoming = true) },
                                onPreviewActiveCall = { viewModel.startCallPreview(incoming = false) },
                                onExportVcf = viewModel::exportVCardToUri,
                                onImportVcf = viewModel::importVCardFromUri,
                                onShareVcf = { viewModel.shareAllVCard(exportEncrypted = false) },
                                onExportBackupJson = viewModel::exportBackupJson,
                                onImportBackupJson = viewModel::importBackupJson
                            )
                        }
                    }
                }
            }
        }
    }

    pendingCallNumber?.let { number ->
        if (activeSims.isNotEmpty()) {
            SimPickerSheet(
                number = number,
                sims = activeSims,
                isArabic = isArabic,
                useArabicNumerals = settings.useArabicNumerals,
                onSelect = viewModel::confirmSimAndCall,
                onDismiss = viewModel::dismissSimPicker
            )
        } else {
            viewModel.dismissSimPicker()
        }
    }
}
