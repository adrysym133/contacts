package phone.alidrisi.data.repository

import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import phone.alidrisi.core.ArabicTextUtils
import phone.alidrisi.core.ContactNameCrypto
import phone.alidrisi.core.PermissionsHelper
import phone.alidrisi.data.local.ContactMetaEntity
import phone.alidrisi.data.local.DaftarDao
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.data.model.DuplicateCluster
import phone.alidrisi.data.model.PhoneLabel
import phone.alidrisi.data.model.PhoneNumberEntry
import java.io.ByteArrayOutputStream

data class AccountSummary(
    val accountName: String,
    val accountType: String,
    val count: Int
)

class ContactsRepository(
    private val context: Context,
    private val dao: DaftarDao
) {
    suspend fun loadContacts(): List<ContactItem> = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.hasPermission(context, android.Manifest.permission.READ_CONTACTS)) {
            return@withContext emptyList()
        }
        val resolver = context.contentResolver
        val metaMap = dao.getAllContactMeta().associateBy { it.contactId }

        data class MutableContact(
            val id: Long,
            val lookupKey: String,
            var rawName: String,
            var photoUri: String?,
            var isFavorite: Boolean,
            var lastUpdated: Long,
            val phones: MutableList<PhoneNumberEntry> = mutableListOf(),
            val emails: MutableList<String> = mutableListOf(),
            var address: String = "",
            var organization: String = "",
            var notes: String = "",
            var accountName: String? = null,
            var accountType: String? = null
        )

        val map = LinkedHashMap<Long, MutableContact>()

        // 1. Query base contacts
        try {
            val projection = arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.LOOKUP_KEY,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
                ContactsContract.Contacts.STARRED,
                ContactsContract.Contacts.CONTACT_LAST_UPDATED_TIMESTAMP
            )
            resolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                projection,
                null,
                null,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY + " ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
                val lookupIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
                val starIdx = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.STARRED)
                val updIdx = cursor.getColumnIndex(ContactsContract.Contacts.CONTACT_LAST_UPDATED_TIMESTAMP)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val lookup = cursor.getString(lookupIdx).orEmpty()
                    val name = cursor.getString(nameIdx).orEmpty()
                    val photo = cursor.getString(photoIdx)
                    val starred = cursor.getInt(starIdx) == 1
                    val updated = if (updIdx >= 0) cursor.getLong(updIdx) else 0L
                    map[id] = MutableContact(
                        id = id,
                        lookupKey = lookup,
                        rawName = name,
                        photoUri = photo,
                        isFavorite = starred,
                        lastUpdated = updated
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Throwable) {
            return@withContext emptyList()
        }

        if (map.isEmpty()) return@withContext emptyList()

        // 2. Query phone numbers
        try {
            resolver.query(
                Phone.CONTENT_URI,
                arrayOf(Phone.CONTACT_ID, Phone.NUMBER, Phone.TYPE, Phone.IS_PRIMARY),
                null,
                null,
                null
            )?.use { cursor ->
                val cidIdx = cursor.getColumnIndexOrThrow(Phone.CONTACT_ID)
                val numIdx = cursor.getColumnIndexOrThrow(Phone.NUMBER)
                val typeIdx = cursor.getColumnIndexOrThrow(Phone.TYPE)
                val primIdx = cursor.getColumnIndexOrThrow(Phone.IS_PRIMARY)

                while (cursor.moveToNext()) {
                    val cid = cursor.getLong(cidIdx)
                    val target = map[cid] ?: continue
                    val number = cursor.getString(numIdx)?.trim().orEmpty()
                    if (number.isEmpty()) continue
                    val label = when (cursor.getInt(typeIdx)) {
                        Phone.TYPE_HOME -> PhoneLabel.HOME
                        Phone.TYPE_WORK -> PhoneLabel.WORK
                        Phone.TYPE_MOBILE -> PhoneLabel.MOBILE
                        else -> PhoneLabel.OTHER
                    }
                    val isPrim = cursor.getInt(primIdx) == 1
                    val key = ArabicTextUtils.normalizePhoneNumber(number)
                    if (target.phones.none { ArabicTextUtils.normalizePhoneNumber(it.number) == key }) {
                        target.phones.add(PhoneNumberEntry(number, label, isPrim))
                    }
                }
            }
        } catch (_: Throwable) {
        }

        // 3. Query emails, address, org, notes from Data table
        try {
            val selection = "${ContactsContract.Data.MIMETYPE} IN (?, ?, ?, ?)"
            val selectionArgs = arrayOf(
                Email.CONTENT_ITEM_TYPE,
                StructuredPostal.CONTENT_ITEM_TYPE,
                Organization.CONTENT_ITEM_TYPE,
                Note.CONTENT_ITEM_TYPE
            )
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data.CONTACT_ID,
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.Data.DATA1,
                    ContactsContract.Data.DATA4
                ),
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                val cidIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.CONTACT_ID)
                val mimeIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.MIMETYPE)
                val d1Idx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA1)
                val d4Idx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA4)

                while (cursor.moveToNext()) {
                    val target = map[cursor.getLong(cidIdx)] ?: continue
                    val mime = cursor.getString(mimeIdx)
                    val d1 = cursor.getString(d1Idx)?.trim().orEmpty()
                    when (mime) {
                        Email.CONTENT_ITEM_TYPE -> if (d1.isNotEmpty() && !target.emails.contains(d1)) {
                            target.emails.add(d1)
                        }
                        StructuredPostal.CONTENT_ITEM_TYPE -> if (d1.isNotEmpty() && target.address.isEmpty()) {
                            target.address = d1
                        }
                        Organization.CONTENT_ITEM_TYPE -> {
                            val title = cursor.getString(d4Idx)?.trim().orEmpty()
                            val combined = listOf(d1, title).filter { it.isNotEmpty() }.joinToString(" • ")
                            if (combined.isNotEmpty()) target.organization = combined
                        }
                        Note.CONTENT_ITEM_TYPE -> if (d1.isNotEmpty()) target.notes = d1
                    }
                }
            }
        } catch (_: Throwable) {
        }

        // 4. Query account info (e.g. Google accounts)
        try {
            resolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(
                    ContactsContract.RawContacts.CONTACT_ID,
                    ContactsContract.RawContacts.ACCOUNT_NAME,
                    ContactsContract.RawContacts.ACCOUNT_TYPE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val cidIdx = cursor.getColumnIndexOrThrow(ContactsContract.RawContacts.CONTACT_ID)
                val accNameIdx = cursor.getColumnIndexOrThrow(ContactsContract.RawContacts.ACCOUNT_NAME)
                val accTypeIdx = cursor.getColumnIndexOrThrow(ContactsContract.RawContacts.ACCOUNT_TYPE)
                while (cursor.moveToNext()) {
                    val target = map[cursor.getLong(cidIdx)] ?: continue
                    if (target.accountName == null) {
                        target.accountName = cursor.getString(accNameIdx)
                        target.accountType = cursor.getString(accTypeIdx)
                    }
                }
            }
        } catch (_: Throwable) {
        }

        map.values.map { m ->
            val meta = metaMap[m.id]
            val isEnc = ContactNameCrypto.isEncrypted(m.rawName)
            val display = if (isEnc) {
                ContactNameCrypto.decryptNameOrNull(m.rawName)
                    ?: meta?.decryptedNameBackup?.takeIf { it.isNotBlank() }
                    ?: m.rawName
            } else {
                m.rawName.ifBlank { m.phones.firstOrNull()?.number.orEmpty() }
            }
            val groups = meta?.groupsCsv
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?.toSet()
                .orEmpty()

            ContactItem(
                id = m.id,
                lookupKey = m.lookupKey,
                displayName = display,
                rawSystemName = m.rawName,
                isEncrypted = isEnc,
                phoneNumbers = m.phones,
                emails = m.emails,
                address = m.address,
                organization = m.organization,
                notes = m.notes,
                photoUri = m.photoUri,
                isFavorite = m.isFavorite || (meta?.isFavoriteLocal == true),
                groups = groups,
                accountName = m.accountName,
                accountType = m.accountType,
                lastUpdated = m.lastUpdated
            )
        }
    }

    suspend fun getAccountsSummary(contacts: List<ContactItem>): List<AccountSummary> = withContext(Dispatchers.Default) {
        contacts
            .filter { !it.accountName.isNullOrBlank() && !it.accountType.isNullOrBlank() }
            .groupBy { it.accountName!! to it.accountType!! }
            .map { (pair, list) -> AccountSummary(pair.first, pair.second, list.size) }
            .sortedByDescending { it.count }
    }

    suspend fun createContact(
        plainName: String,
        phones: List<PhoneNumberEntry>,
        email: String,
        address: String,
        organization: String,
        notes: String,
        photoUri: String?,
        isFavorite: Boolean,
        groups: Set<String>,
        encryptName: Boolean
    ): Long? = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.hasPermission(context, android.Manifest.permission.WRITE_CONTACTS)) {
            return@withContext null
        }
        val cleanName = plainName.trim()
        val storedName = if (encryptName && cleanName.isNotEmpty()) {
            ContactNameCrypto.encryptName(cleanName)
        } else {
            cleanName
        }

        val ops = ArrayList<ContentProviderOperation>()
        val rawIndex = ops.size
        ops.add(
            ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                .withValue(ContactsContract.RawContacts.STARRED, if (isFavorite) 1 else 0)
                .build()
        )

        if (storedName.isNotEmpty()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(ContactsContract.Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(StructuredName.DISPLAY_NAME, storedName)
                    .withValue(StructuredName.GIVEN_NAME, storedName)
                    .build()
            )
        }

        phones.filter { it.number.isNotBlank() }.forEachIndexed { idx, entry ->
            val phoneType = when (entry.label) {
                PhoneLabel.MOBILE -> Phone.TYPE_MOBILE
                PhoneLabel.WORK -> Phone.TYPE_WORK
                PhoneLabel.HOME -> Phone.TYPE_HOME
                PhoneLabel.OTHER -> Phone.TYPE_OTHER
            }
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(ContactsContract.Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE)
                    .withValue(Phone.NUMBER, ArabicTextUtils.toWesternDigits(entry.number.trim()))
                    .withValue(Phone.TYPE, phoneType)
                    .withValue(Phone.IS_PRIMARY, if (idx == 0) 1 else 0)
                    .build()
            )
        }

        if (email.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(ContactsContract.Data.MIMETYPE, Email.CONTENT_ITEM_TYPE)
                    .withValue(Email.ADDRESS, email.trim())
                    .withValue(Email.TYPE, Email.TYPE_OTHER)
                    .build()
            )
        }

        if (address.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(ContactsContract.Data.MIMETYPE, StructuredPostal.CONTENT_ITEM_TYPE)
                    .withValue(StructuredPostal.FORMATTED_ADDRESS, address.trim())
                    .build()
            )
        }

        if (organization.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(ContactsContract.Data.MIMETYPE, Organization.CONTENT_ITEM_TYPE)
                    .withValue(Organization.COMPANY, organization.trim())
                    .build()
            )
        }

        if (notes.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(ContactsContract.Data.MIMETYPE, Note.CONTENT_ITEM_TYPE)
                    .withValue(Note.NOTE, notes.trim())
                    .build()
            )
        }

        val photoBytes = photoUri?.let { readCompressedPhotoBytes(Uri.parse(it)) }
        if (photoBytes != null) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawIndex)
                    .withValue(ContactsContract.Data.MIMETYPE, Photo.CONTENT_ITEM_TYPE)
                    .withValue(Photo.PHOTO, photoBytes)
                    .build()
            )
        }

        return@withContext try {
            val results = context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            val rawId = results.firstOrNull()?.uri?.let { ContentUris.parseId(it) } ?: return@withContext null
            val contactId = findContactIdForRawContact(rawId) ?: rawId
            dao.upsertContactMeta(
                ContactMetaEntity(
                    contactId = contactId,
                    isFavoriteLocal = isFavorite,
                    groupsCsv = groups.joinToString("|"),
                    decryptedNameBackup = if (encryptName) cleanName else "",
                    rawEncryptedName = if (encryptName) storedName else ""
                )
            )
            contactId
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun updateContact(
        contactId: Long,
        plainName: String,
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
    ): Boolean = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.hasPermission(context, android.Manifest.permission.WRITE_CONTACTS)) {
            return@withContext false
        }
        val cleanName = plainName.trim()
        val storedName = if (encryptName && cleanName.isNotEmpty()) {
            ContactNameCrypto.encryptName(cleanName)
        } else {
            cleanName
        }

        val rawId = findFirstRawContactId(contactId) ?: return@withContext false
        val ops = ArrayList<ContentProviderOperation>()

        // Update starred status on Contacts table
        ops.add(
            ContentProviderOperation.newUpdate(ContactsContract.Contacts.CONTENT_URI)
                .withSelection("${ContactsContract.Contacts._ID} = ?", arrayOf(contactId.toString()))
                .withValue(ContactsContract.Contacts.STARRED, if (isFavorite) 1 else 0)
                .build()
        )

        // Replace name, phones, emails, address, org, notes cleanly for this raw contact
        val mimeTypesToReplace = listOf(
            StructuredName.CONTENT_ITEM_TYPE,
            Phone.CONTENT_ITEM_TYPE,
            Email.CONTENT_ITEM_TYPE,
            StructuredPostal.CONTENT_ITEM_TYPE,
            Organization.CONTENT_ITEM_TYPE,
            Note.CONTENT_ITEM_TYPE
        )
        mimeTypesToReplace.forEach { mime ->
            ops.add(
                ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                    .withSelection(
                        "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                        arrayOf(rawId.toString(), mime)
                    )
                    .build()
            )
        }

        if (storedName.isNotEmpty()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                    .withValue(ContactsContract.Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(StructuredName.DISPLAY_NAME, storedName)
                    .withValue(StructuredName.GIVEN_NAME, storedName)
                    .build()
            )
        }

        phones.filter { it.number.isNotBlank() }.forEachIndexed { idx, entry ->
            val phoneType = when (entry.label) {
                PhoneLabel.MOBILE -> Phone.TYPE_MOBILE
                PhoneLabel.WORK -> Phone.TYPE_WORK
                PhoneLabel.HOME -> Phone.TYPE_HOME
                PhoneLabel.OTHER -> Phone.TYPE_OTHER
            }
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                    .withValue(ContactsContract.Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE)
                    .withValue(Phone.NUMBER, ArabicTextUtils.toWesternDigits(entry.number.trim()))
                    .withValue(Phone.TYPE, phoneType)
                    .withValue(Phone.IS_PRIMARY, if (idx == 0) 1 else 0)
                    .build()
            )
        }

        if (email.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                    .withValue(ContactsContract.Data.MIMETYPE, Email.CONTENT_ITEM_TYPE)
                    .withValue(Email.ADDRESS, email.trim())
                    .withValue(Email.TYPE, Email.TYPE_OTHER)
                    .build()
            )
        }

        if (address.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                    .withValue(ContactsContract.Data.MIMETYPE, StructuredPostal.CONTENT_ITEM_TYPE)
                    .withValue(StructuredPostal.FORMATTED_ADDRESS, address.trim())
                    .build()
            )
        }

        if (organization.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                    .withValue(ContactsContract.Data.MIMETYPE, Organization.CONTENT_ITEM_TYPE)
                    .withValue(Organization.COMPANY, organization.trim())
                    .build()
            )
        }

        if (notes.isNotBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                    .withValue(ContactsContract.Data.MIMETYPE, Note.CONTENT_ITEM_TYPE)
                    .withValue(Note.NOTE, notes.trim())
                    .build()
            )
        }

        if (photoChanged) {
            ops.add(
                ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                    .withSelection(
                        "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                        arrayOf(rawId.toString(), Photo.CONTENT_ITEM_TYPE)
                    )
                    .build()
            )
            val bytes = photoUri?.let { readCompressedPhotoBytes(Uri.parse(it)) }
            if (bytes != null) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                        .withValue(ContactsContract.Data.MIMETYPE, Photo.CONTENT_ITEM_TYPE)
                        .withValue(Photo.PHOTO, bytes)
                        .build()
                )
            }
        }

        return@withContext try {
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            dao.upsertContactMeta(
                ContactMetaEntity(
                    contactId = contactId,
                    isFavoriteLocal = isFavorite,
                    groupsCsv = groups.joinToString("|"),
                    decryptedNameBackup = if (encryptName) cleanName else "",
                    rawEncryptedName = if (encryptName) storedName else ""
                )
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun deleteContact(contactId: Long, lookupKey: String): Boolean = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.hasPermission(context, android.Manifest.permission.WRITE_CONTACTS)) {
            return@withContext false
        }
        return@withContext try {
            val uri = ContactsContract.Contacts.getLookupUri(contactId, lookupKey)
                ?: ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            val rows = context.contentResolver.delete(uri, null, null)
            dao.deleteContactMeta(contactId)
            rows > 0
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun toggleFavorite(contact: ContactItem): Boolean = withContext(Dispatchers.IO) {
        val next = !contact.isFavorite
        val existingMeta = dao.getContactMeta(contact.id)
        dao.upsertContactMeta(
            (existingMeta ?: ContactMetaEntity(contactId = contact.id)).copy(
                isFavoriteLocal = next,
                lastUpdated = System.currentTimeMillis()
            )
        )
        if (PermissionsHelper.hasPermission(context, android.Manifest.permission.WRITE_CONTACTS)) {
            try {
                val values = android.content.ContentValues().apply {
                    put(ContactsContract.Contacts.STARRED, if (next) 1 else 0)
                }
                context.contentResolver.update(
                    ContactsContract.Contacts.CONTENT_URI,
                    values,
                    "${ContactsContract.Contacts._ID} = ?",
                    arrayOf(contact.id.toString())
                )
            } catch (_: Throwable) {
            }
        }
        next
    }

    suspend fun setContactEncryption(contact: ContactItem, encrypt: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!PermissionsHelper.hasPermission(context, android.Manifest.permission.WRITE_CONTACTS)) {
            return@withContext false
        }
        if (contact.isEncrypted == encrypt) return@withContext true
        val rawId = findFirstRawContactId(contact.id) ?: return@withContext false
        val newSystemName = if (encrypt) {
            ContactNameCrypto.encryptName(contact.displayName)
        } else {
            contact.displayName
        }

        val ops = arrayListOf(
            ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                .withSelection(
                    "${ContactsContract.Data.RAW_CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                    arrayOf(rawId.toString(), StructuredName.CONTENT_ITEM_TYPE)
                )
                .build(),
            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                .withValue(ContactsContract.Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
                .withValue(StructuredName.DISPLAY_NAME, newSystemName)
                .withValue(StructuredName.GIVEN_NAME, newSystemName)
                .build()
        )
        return@withContext try {
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            val prev = dao.getContactMeta(contact.id)
            dao.upsertContactMeta(
                (prev ?: ContactMetaEntity(contactId = contact.id)).copy(
                    decryptedNameBackup = if (encrypt) contact.displayName else "",
                    rawEncryptedName = if (encrypt) newSystemName else "",
                    lastUpdated = System.currentTimeMillis()
                )
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun bulkSetEncryption(contacts: List<ContactItem>, encrypt: Boolean): Int {
        var changed = 0
        contacts.filter { it.isEncrypted != encrypt }.forEach { contact ->
            if (setContactEncryption(contact, encrypt)) changed++
        }
        return changed
    }

    suspend fun updateContactGroups(contactId: Long, groups: Set<String>) {
        val prev = dao.getContactMeta(contactId)
        dao.upsertContactMeta(
            (prev ?: ContactMetaEntity(contactId = contactId)).copy(
                groupsCsv = groups.joinToString("|"),
                lastUpdated = System.currentTimeMillis()
            )
        )
    }

    fun findDuplicates(contacts: List<ContactItem>): List<DuplicateCluster> {
        val clusters = mutableListOf<DuplicateCluster>()
        val usedIds = mutableSetOf<Long>()

        // 1. Same normalized phone number
        val byPhone = mutableMapOf<String, MutableList<ContactItem>>()
        contacts.forEach { contact ->
            contact.phoneNumbers.forEach { phone ->
                val key = ArabicTextUtils.phoneMatchKey(phone.number)
                if (key.length >= 7) {
                    byPhone.getOrPut(key) { mutableListOf() }.add(contact)
                }
            }
        }
        byPhone.forEach { (key, list) ->
            val distinct = list.distinctBy { it.id }
            if (distinct.size > 1) {
                clusters.add(DuplicateCluster("phone_$key", "نفس الرقم: $key", distinct))
                distinct.forEach { usedIds.add(it.id) }
            }
        }

        // 2. Same normalized Arabic/Latin name (excluding already grouped contacts)
        val byName = contacts
            .filter { it.id !in usedIds && it.displayName.isNotBlank() }
            .groupBy { ArabicTextUtils.normalizeForSearch(it.displayName) }
        byName.forEach { (normName, list) ->
            if (normName.length >= 2 && list.size > 1) {
                clusters.add(DuplicateCluster("name_$normName", "نفس الاسم: ${list.first().displayName}", list))
            }
        }

        return clusters
    }

    suspend fun mergeDuplicateCluster(cluster: DuplicateCluster, keepEncrypted: Boolean): Boolean {
        if (cluster.contacts.size < 2) return false
        val primary = cluster.contacts.first()
        val allPhones = cluster.contacts
            .flatMap { it.phoneNumbers }
            .distinctBy { ArabicTextUtils.phoneMatchKey(it.number) }
        val email = cluster.contacts.flatMap { it.emails }.firstOrNull().orEmpty()
        val address = cluster.contacts.map { it.address }.firstOrNull { it.isNotBlank() }.orEmpty()
        val org = cluster.contacts.map { it.organization }.firstOrNull { it.isNotBlank() }.orEmpty()
        val notes = cluster.contacts.map { it.notes }.filter { it.isNotBlank() }.distinct().joinToString("\n")
        val groups = cluster.contacts.flatMap { it.groups }.toSet()
        val isFav = cluster.contacts.any { it.isFavorite }

        val updated = updateContact(
            contactId = primary.id,
            plainName = primary.displayName,
            phones = allPhones,
            email = email,
            address = address,
            organization = org,
            notes = notes,
            photoUri = primary.photoUri,
            photoChanged = false,
            isFavorite = isFav,
            groups = groups,
            encryptName = keepEncrypted || primary.isEncrypted
        )
        if (!updated) return false
        cluster.contacts.drop(1).forEach { dup ->
            deleteContact(dup.id, dup.lookupKey)
        }
        return true
    }

    private fun findFirstRawContactId(contactId: Long): Long? {
        return try {
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID),
                "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                arrayOf(contactId.toString()),
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun findContactIdForRawContact(rawId: Long): Long? {
        return try {
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts.CONTACT_ID),
                "${ContactsContract.RawContacts._ID} = ?",
                arrayOf(rawId.toString()),
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun readCompressedPhotoBytes(uri: Uri): ByteArray? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream) ?: return null
                val scaled = Bitmap.createScaledBitmap(bmp, 256, 256, true)
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                out.toByteArray()
            }
        } catch (_: Throwable) {
            null
        }
    }
}
