package phone.alidrisi

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import phone.alidrisi.core.SimManager
import phone.alidrisi.core.VoiceChangerEngine
import phone.alidrisi.data.local.CustomGroupEntity
import phone.alidrisi.data.local.DaftarDatabase
import phone.alidrisi.data.local.SettingsPreferences
import phone.alidrisi.data.repository.CallLogRepository
import phone.alidrisi.data.repository.ContactsRepository
import phone.alidrisi.data.repository.VCardRepository
import phone.alidrisi.telecom.CallNotificationHelper

class DaftarApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: DaftarDatabase
        private set
    lateinit var settingsPreferences: SettingsPreferences
        private set
    lateinit var simManager: SimManager
        private set
    lateinit var contactsRepository: ContactsRepository
        private set
    lateinit var callLogRepository: CallLogRepository
        private set
    lateinit var vCardRepository: VCardRepository
        private set
    lateinit var voiceChangerEngine: VoiceChangerEngine
        private set

    override fun onCreate() {
        super.onCreate()
        database = DaftarDatabase.getInstance(this)
        settingsPreferences = SettingsPreferences(this)
        simManager = SimManager(this)
        contactsRepository = ContactsRepository(this, database.dao())
        callLogRepository = CallLogRepository(this, database.dao())
        vCardRepository = VCardRepository(this)
        voiceChangerEngine = VoiceChangerEngine()

        CallNotificationHelper.ensureChannels(this)

        // Seed built-in customizable groups
        appScope.launch {
            val dao = database.dao()
            dao.insertGroup(CustomGroupEntity("العائلة", colorIndex = 0, isBuiltIn = true))
            dao.insertGroup(CustomGroupEntity("العمل", colorIndex = 1, isBuiltIn = true))
            dao.insertGroup(CustomGroupEntity("الأصدقاء", colorIndex = 2, isBuiltIn = true))
        }
    }
}
