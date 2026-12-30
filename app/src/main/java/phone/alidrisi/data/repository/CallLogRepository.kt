package phone.alidrisi.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.provider.CallLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.core.ContactNameCrypto
import phone.alidrisi.core.PermissionsHelper
import phone.alidrisi.data.local.CallNoteEntity
import phone.alidrisi.data.local.DaftarDao
import phone.alidrisi.data.model.CallLogItem
import phone.alidrisi.data.model.CallType
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.data.model.SimInfo

class CallLogRepository(
    private val context: Context,
    private val dao: DaftarDao
) {
    @SuppressLint("MissingPermission")
    suspend fun loadCallLogs(
        contacts: List<ContactItem>,
        sims: List<SimInfo>,
        blockedKeys: Set<String>
    ): List<CallLogItem> = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.hasPermission(context, android.Manifest.permission.READ_CALL_LOG)) {
            return@withContext emptyList()
        }

        val contactsByKey = mutableMapOf<String, ContactItem>()
        contacts.forEach { contact ->
            contact.phoneNumbers.forEach { phone ->
                val key = ArabicTextUtils.phoneMatchKey(phone.number)
                if (key.isNotEmpty()) contactsByKey[key] = contact
            }
        }
        val simsBySubId = sims.associateBy { it.subscriptionId.toString() }
        val notesById = mutableMapOf<Long, String>()
        // Quick snapshot of saved call notes is synced reactively in ViewModel too

        val items = mutableListOf<CallLogItem>()
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.PHONE_ACCOUNT_ID
        )

        try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                val typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
                val accIdx = cursor.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)

                var count = 0
                while (cursor.moveToNext() && count < 300) {
                    count++
                    val id = cursor.getLong(idIdx)
                    val number = cursor.getString(numIdx).orEmpty()
                    val cachedName = cursor.getString(nameIdx).orEmpty()
                    val rawType = cursor.getInt(typeIdx)
                    val date = cursor.getLong(dateIdx)
                    val duration = cursor.getLong(durIdx)
                    val accountId = if (accIdx >= 0) cursor.getString(accIdx).orEmpty() else ""

                    val matchKey = ArabicTextUtils.phoneMatchKey(number)
                    val matchedContact = contactsByKey[matchKey]
                    val isBlocked = matchKey.isNotEmpty() && matchKey in blockedKeys

                    val callType = when {
                        isBlocked || rawType == CallLog.Calls.BLOCKED_TYPE -> CallType.BLOCKED
                        rawType == CallLog.Calls.INCOMING_TYPE -> CallType.INCOMING
                        rawType == CallLog.Calls.OUTGOING_TYPE -> CallType.OUTGOING
                        rawType == CallLog.Calls.REJECTED_TYPE -> CallType.REJECTED
                        else -> CallType.MISSED
                    }

                    val rawSystem = matchedContact?.rawSystemName ?: cachedName
                    val isEnc = matchedContact?.isEncrypted ?: ContactNameCrypto.isEncrypted(cachedName)
                    val display = matchedContact?.displayName
                        ?: ContactNameCrypto.decryptNameOrNull(cachedName)
                        ?: cachedName.ifBlank { number }

                    val sim = simsBySubId[accountId]
                        ?: sims.firstOrNull { accountId.contains(it.subscriptionId.toString()) }

                    items.add(
                        CallLogItem(
                            id = id,
                            number = number,
                            displayName = display.ifBlank { number },
                            rawSystemName = rawSystem,
                            isEncrypted = isEnc,
                            isKnownContact = matchedContact != null,
                            contactId = matchedContact?.id,
                            photoUri = matchedContact?.photoUri,
                            type = callType,
                            timestamp = date,
                            durationSeconds = duration,
                            subscriptionId = sim?.subscriptionId,
                            simSlotIndex = sim?.slotIndex,
                            simCarrierName = sim?.carrierName,
                            note = notesById[id].orEmpty()
                        )
                    )
                }
            }
        } catch (_: Throwable) {
        }
        items
    }

    @SuppressLint("MissingPermission")
    suspend fun deleteCallLogEntry(id: Long): Boolean = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.hasPermission(context, android.Manifest.permission.WRITE_CALL_LOG)) {
            return@withContext false
        }
        return@withContext try {
            context.contentResolver.delete(
                CallLog.Calls.CONTENT_URI,
                "${CallLog.Calls._ID} = ?",
                arrayOf(id.toString())
            ) > 0
        } catch (_: Throwable) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun clearAllCallLogs(): Boolean = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.hasPermission(context, android.Manifest.permission.WRITE_CALL_LOG)) {
            return@withContext false
        }
        return@withContext try {
            context.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null) >= 0
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun saveCallNote(callLogId: Long, number: String, note: String) {
        dao.upsertCallNote(
            CallNoteEntity(
                callLogId = callLogId,
                phoneKey = ArabicTextUtils.phoneMatchKey(number),
                note = note.trim()
            )
        )
    }
}
