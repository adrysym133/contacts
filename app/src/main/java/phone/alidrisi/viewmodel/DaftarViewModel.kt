package phone.alidrisi.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import phone.alidrisi.DaftarApplication
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.core.PermissionsHelper
import phone.alidrisi.data.local.BlockedNumberEntity
import phone.alidrisi.data.local.CustomGroupEntity
import phone.alidrisi.data.local.UserSettings
import phone.alidrisi.data.model.CallLogItem
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.data.model.ContactSortOrder
import phone.alidrisi.data.model.DefaultSimPreference
import phone.alidrisi.data.model.DevicePermissionStatus
import phone.alidrisi.data.model.DuplicateCluster
import phone.alidrisi.data.model.PhoneNumberEntry
import phone.alidrisi.data.model.SimInfo
import phone.alidrisi.data.repository.AccountSummary
import phone.alidrisi.telecom.CallManager

enum class MainTab { DIALER, RECENTS, CONTACTS, TOOLS }

sealed interface AppSubScreen {
    data object None : AppSubScreen
    data class ContactDetail(val contactId: Long) : AppSubScreen
    data class ContactEditor(val contactId: Long? = null, val initialNumber: String = "") : AppSubScreen
    data object EncryptionVault : AppSubScreen
    data object DuplicateMerger : AppSubScreen
    data object BlockedNumbers : AppSubScreen
    data object PermissionsGuide : AppSubScreen
    data object VoiceStudio : AppSubScreen
}

class DaftarViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DaftarApplication
    private val dao = app.database.dao()
    val voiceChangerEngine = app.voiceChangerEngine

    val settings: StateFlow<UserSettings> = app.settingsPreferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val blockedNumbers: StateFlow<List<BlockedNumberEntity>> = dao.observeBlockedNumbers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customGroups: StateFlow<List<CustomGroupEntity>> = dao.observeGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val callNotes = dao.observeCallNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _permissionStatus = MutableStateFlow(PermissionsHelper.checkStatus(application))
    val permissionStatus: StateFlow<DevicePermissionStatus> = _permissionStatus.asStateFlow()

    private val _activeSims = MutableStateFlow<List<SimInfo>>(emptyList())
    val activeSims: StateFlow<List<SimInfo>> = _activeSims.asStateFlow()

    private val _rawContacts = MutableStateFlow<List<ContactItem>>(emptyList())
    val contacts: StateFlow<List<ContactItem>> = combine(_rawContacts, settings) { list, s ->
        when (s.sortOrder) {
            ContactSortOrder.FIRST_NAME -> list.sortedBy { ArabicTextUtils.normalizeForSearch(it.displayName) }
            ContactSortOrder.LAST_NAME -> list.sortedBy {
                ArabicTextUtils.normalizeForSearch(it.displayName.substringAfterLast(' '))
            }
            ContactSortOrder.RECENT -> list.sortedByDescending { it.lastUpdated }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _rawCallLogs = MutableStateFlow<List<CallLogItem>>(emptyList())
    val callLogs: StateFlow<List<CallLogItem>> = combine(_rawCallLogs, callNotes, blockedNumbers) { logs, notes, blocked ->
        val notesMap = notes.associateBy { it.callLogId }
        val blockedSet = blocked.map { it.normalizedNumber }.toSet()
        logs.map { item ->
            val key = ArabicTextUtils.phoneMatchKey(item.number)
            val isBlk = key.isNotEmpty() && key in blockedSet
            item.copy(
                note = notesMap[item.id]?.note.orEmpty(),
                type = if (isBlk) phone.alidrisi.data.model.CallType.BLOCKED else item.type
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _accountsSummary = MutableStateFlow<List<AccountSummary>>(emptyList())
    val accountsSummary: StateFlow<List<AccountSummary>> = _accountsSummary.asStateFlow()

    private val _duplicates = MutableStateFlow<List<DuplicateCluster>>(emptyList())
    val duplicates: StateFlow<List<DuplicateCluster>> = _duplicates.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _dialedNumber = MutableStateFlow("")
    val dialedNumber: StateFlow<String> = _dialedNumber.asStateFlow()

    private val _selectedTab = MutableStateFlow(MainTab.DIALER)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _subScreen = MutableStateFlow<AppSubScreen>(AppSubScreen.None)
    val subScreen: StateFlow<AppSubScreen> = _subScreen.asStateFlow()

    private val _pendingCallNumber = MutableStateFlow<String?>(null)
    val pendingCallNumber: StateFlow<String?> = _pendingCallNumber.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    private var selectedSimSlotForSession: Int? = null

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            _isLoading.value = true
            val status = PermissionsHelper.checkStatus(app)
            _permissionStatus.value = status

            val sims = app.simManager.getActiveSims()
            _activeSims.value = sims

            val loadedContacts = app.contactsRepository.loadContacts()
            _rawContacts.value = loadedContacts
            CallManager.updateContactsCache(loadedContacts)

            _accountsSummary.value = app.contactsRepository.getAccountsSummary(loadedContacts)
            _duplicates.value = app.contactsRepository.findDuplicates(loadedContacts)

            val blockedKeys = dao.getAllBlockedNumbers().map { it.normalizedNumber }.toSet()
            _rawCallLogs.value = app.callLogRepository.loadCallLogs(loadedContacts, sims, blockedKeys)
            _isLoading.value = false
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        _subScreen.value = AppSubScreen.None
    }

    fun openSubScreen(screen: AppSubScreen) {
        _subScreen.value = screen
    }

    fun popSubScreen() {
        _subScreen.value = AppSubScreen.None
    }

    fun updateDialedNumber(value: String) {
        _dialedNumber.value = ArabicTextUtils.toWesternDigits(value).take(32)
    }

    fun appendDialDigit(ch: String) {
        if (_dialedNumber.value.length < 32) {
            _dialedNumber.value += ch
        }
    }

    fun backspaceDialDigit() {
        if (_dialedNumber.value.isNotEmpty()) {
            _dialedNumber.value = _dialedNumber.value.dropLast(1)
        }
    }

    fun clearDialNumber() {
        _dialedNumber.value = ""
    }

    fun initiateCall(number: String, forceSim: SimInfo? = null) {
        val clean = ArabicTextUtils.toWesternDigits(number).trim()
        if (clean.isEmpty()) return
        val isAr = settings.value.isArabic
        if (forceSim != null) {
            app.simManager.placeCall(clean, forceSim, isAr)
            return
        }

        val sims = _activeSims.value
        val pref = settings.value.defaultSim
        when {
            sims.size >= 2 && pref == DefaultSimPreference.ASK_EVERY_TIME -> {
                _pendingCallNumber.value = clean
            }
            sims.isNotEmpty() && pref == DefaultSimPreference.SIM_1 -> {
                app.simManager.placeCall(clean, sims.firstOrNull { it.slotIndex == 0 } ?: sims.first(), isAr)
            }
            sims.isNotEmpty() && pref == DefaultSimPreference.SIM_2 -> {
                app.simManager.placeCall(clean, sims.firstOrNull { it.slotIndex == 1 } ?: sims.last(), isAr)
            }
            else -> {
                val chosen = selectedSimSlotForSession?.let { slot -> sims.firstOrNull { it.slotIndex == slot } }
                    ?: sims.firstOrNull()
                app.simManager.placeCall(clean, chosen, isAr)
            }
        }
    }

    fun dismissSimPicker() {
        _pendingCallNumber.value = null
    }

    fun confirmSimAndCall(sim: SimInfo) {
        val number = _pendingCallNumber.value ?: return
        _pendingCallNumber.value = null
        selectedSimSlotForSession = sim.slotIndex
        app.simManager.placeCall(number, sim, settings.value.isArabic)
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            app.settingsPreferences.update(transform)
        }
    }

    fun saveContact(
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
        encryptName: Boolean,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val isAr = settings.value.isArabic
            val ok = if (contactId == null) {
                app.contactsRepository.createContact(
                    name, phones, email, address, organization, notes, photoUri, isFavorite, groups, encryptName
                ) != null
            } else {
                app.contactsRepository.updateContact(
                    contactId, name, phones, email, address, organization, notes, photoUri, photoChanged, isFavorite, groups, encryptName
                )
            }
            if (ok) {
                refreshAll()
                _toastMessage.emit(
                    if (isAr) {
                        if (encryptName) "تم حفظ جهة الاتصال وتشفير الاسم" else "تم حفظ جهة الاتصال"
                    } else {
                        if (encryptName) "Contact saved with encrypted name" else "Contact saved"
                    }
                )
            } else {
                _toastMessage.emit(
                    if (isAr) "يرجى منح صلاحية الكتابة في جهات الاتصال" else "Please grant contacts write permission"
                )
            }
            onDone(ok)
        }
    }

    fun deleteContact(contact: ContactItem, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val ok = app.contactsRepository.deleteContact(contact.id, contact.lookupKey)
            val isAr = settings.value.isArabic
            if (ok) {
                refreshAll()
                _toastMessage.emit(if (isAr) "تم حذف جهة الاتصال" else "Contact deleted")
                onDone()
            } else {
                _toastMessage.emit(if (isAr) "تعذّر حذف جهة الاتصال" else "Failed to delete contact")
            }
        }
    }

    fun toggleFavorite(contact: ContactItem) {
        viewModelScope.launch {
            app.contactsRepository.toggleFavorite(contact)
            refreshAll()
        }
    }

    fun toggleContactEncryption(contact: ContactItem) {
        viewModelScope.launch {
            val target = !contact.isEncrypted
            val ok = app.contactsRepository.setContactEncryption(contact, target)
            val isAr = settings.value.isArabic
            if (ok) {
                refreshAll()
                _toastMessage.emit(
                    if (target) {
                        if (isAr) "تم تشفير الاسم وحمايته من التطبيقات الأخرى" else "Name encrypted"
                    } else {
                        if (isAr) "تم فك تشفير الاسم" else "Name decrypted"
                    }
                )
            } else {
                _toastMessage.emit(if (isAr) "تعذّر تعديل حالة التشفير" else "Failed to update encryption")
            }
        }
    }

    fun bulkEncryptAll(encrypt: Boolean) {
        viewModelScope.launch {
            val count = app.contactsRepository.bulkSetEncryption(_rawContacts.value, encrypt)
            refreshAll()
            val isAr = settings.value.isArabic
            _toastMessage.emit(
                if (isAr) {
                    if (encrypt) "تم تشفير $count جهة اتصال" else "تم فك تشفير $count جهة اتصال"
                } else {
                    if (encrypt) "Encrypted $count contacts" else "Decrypted $count contacts"
                }
            )
        }
    }

    fun addCustomGroup(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            dao.insertGroup(CustomGroupEntity(clean, colorIndex = (clean.hashCode() and 3), isBuiltIn = false))
            _toastMessage.emit(if (settings.value.isArabic) "تمت إضافة المجموعة" else "Group added")
        }
    }

    fun deleteCustomGroup(name: String) {
        viewModelScope.launch {
            dao.deleteGroup(name)
        }
    }

    fun blockNumber(number: String, reason: String = "") {
        val key = ArabicTextUtils.phoneMatchKey(number)
        if (key.isEmpty()) return
        viewModelScope.launch {
            dao.insertBlockedNumber(
                BlockedNumberEntity(
                    normalizedNumber = key,
                    displayNumber = number.trim(),
                    reason = reason.trim()
                )
            )
            refreshAll()
            _toastMessage.emit(if (settings.value.isArabic) "تم حظر الرقم" else "Number blocked")
        }
    }

    fun unblockNumber(normalized: String) {
        viewModelScope.launch {
            dao.deleteBlockedNumber(normalized)
            refreshAll()
            _toastMessage.emit(if (settings.value.isArabic) "تم رفع الحظر" else "Number unblocked")
        }
    }

    fun deleteCallLog(id: Long) {
        viewModelScope.launch {
            app.callLogRepository.deleteCallLogEntry(id)
            refreshAll()
        }
    }

    fun clearAllCallLogs() {
        viewModelScope.launch {
            app.callLogRepository.clearAllCallLogs()
            refreshAll()
            _toastMessage.emit(if (settings.value.isArabic) "تم مسح سجل المكالمات" else "Call log cleared")
        }
    }

    fun saveCallNote(callLogId: Long, number: String, note: String) {
        viewModelScope.launch {
            app.callLogRepository.saveCallNote(callLogId, number, note)
            _toastMessage.emit(if (settings.value.isArabic) "تم حفظ الملاحظة" else "Note saved")
        }
    }

    fun mergeDuplicate(cluster: DuplicateCluster) {
        viewModelScope.launch {
            val autoEnc = settings.value.autoEncryptNewContacts
            val ok = app.contactsRepository.mergeDuplicateCluster(cluster, keepEncrypted = autoEnc)
            refreshAll()
            val isAr = settings.value.isArabic
            _toastMessage.emit(
                if (ok) (if (isAr) "تم دمج جهات الاتصال المكررة" else "Duplicates merged")
                else (if (isAr) "تعذّر الدمج — تحقق من الصلاحيات" else "Merge failed")
            )
        }
    }

    fun exportVCardToUri(uri: Uri, exportEncrypted: Boolean = false) {
        viewModelScope.launch {
            val ok = app.vCardRepository.writeVCardToUri(uri, _rawContacts.value, exportEncrypted)
            val isAr = settings.value.isArabic
            _toastMessage.emit(
                if (ok) (if (isAr) "تم تصدير ملف vCard (.vcf) بنجاح" else "Exported vCard (.vcf)")
                else (if (isAr) "تعذّر التصدير" else "Export failed")
            )
        }
    }

    fun shareAllVCard(exportEncrypted: Boolean = false) {
        viewModelScope.launch {
            app.vCardRepository.shareContactsAsVCard(_rawContacts.value, exportEncryptedNames = exportEncrypted)
        }
    }

    fun shareSingleContact(contact: ContactItem) {
        viewModelScope.launch {
            app.vCardRepository.shareContactsAsVCard(
                listOf(contact),
                fileName = "contact_${contact.id}.vcf",
                exportEncryptedNames = false
            )
        }
    }

    fun importVCardFromUri(uri: Uri) {
        viewModelScope.launch {
            val parsed = app.vCardRepository.parseVCardFromUri(uri)
            val encryptNew = settings.value.autoEncryptNewContacts
            var imported = 0
            parsed.forEach { entry ->
                val id = app.contactsRepository.createContact(
                    plainName = entry.name,
                    phones = entry.phones,
                    email = entry.email,
                    address = entry.address,
                    organization = entry.org,
                    notes = entry.notes,
                    photoUri = null,
                    isFavorite = false,
                    groups = emptySet(),
                    encryptName = encryptNew
                )
                if (id != null) imported++
            }
            refreshAll()
            val isAr = settings.value.isArabic
            _toastMessage.emit(
                if (isAr) "تم استيراد $imported جهة اتصال" else "Imported $imported contacts"
            )
        }
    }

    fun exportBackupJson(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            val ok = app.vCardRepository.exportFullBackupJson(uri, _rawContacts.value, passphrase)
            val isAr = settings.value.isArabic
            _toastMessage.emit(
                if (ok) (if (isAr) "تم إنشاء النسخة الاحتياطية بنجاح" else "Backup created")
                else (if (isAr) "تعذّر إنشاء النسخة الاحتياطية" else "Backup failed")
            )
        }
    }

    fun importBackupJson(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            val (ok, entries) = app.vCardRepository.importFullBackupJson(uri, passphrase)
            val isAr = settings.value.isArabic
            if (!ok) {
                _toastMessage.emit(
                    if (isAr) "تعذّر الاستعادة — تحقق من الملف أو كلمة المرور" else "Restore failed — check file or passphrase"
                )
                return@launch
            }
            val encryptNew = settings.value.autoEncryptNewContacts
            var count = 0
            entries.forEach { entry ->
                val id = app.contactsRepository.createContact(
                    plainName = entry.name,
                    phones = entry.phones,
                    email = entry.email,
                    address = entry.address,
                    organization = entry.org,
                    notes = entry.notes,
                    photoUri = null,
                    isFavorite = false,
                    groups = emptySet(),
                    encryptName = encryptNew
                )
                if (id != null) count++
            }
            refreshAll()
            _toastMessage.emit(
                if (isAr) "تمت استعادة $count جهة اتصال" else "Restored $count contacts"
            )
        }
    }

    fun startCallPreview(incoming: Boolean) {
        val sampleContact = _rawContacts.value.firstOrNull()
        val isAr = settings.value.isArabic
        CallManager.startPreviewCall(
            displayName = sampleContact?.displayName ?: if (isAr) "معاينة مكالمة واردة" else "Sample Caller",
            phoneNumber = sampleContact?.primaryPhone ?: "+966 50 000 0000",
            incoming = incoming,
            isEncrypted = sampleContact?.isEncrypted ?: true,
            simSlot = 0
        )
    }
}
