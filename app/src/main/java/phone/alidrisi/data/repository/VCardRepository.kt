package phone.alidrisi.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import phone.alidrisi.core.ContactNameCrypto
import phone.alidrisi.data.model.ContactItem
import phone.alidrisi.data.model.PhoneLabel
import phone.alidrisi.data.model.PhoneNumberEntry
import java.io.File

/**
 * Handles standards-compliant vCard 3.0 (.vcf) export/import with full UTF-8 Arabic support,
 * portable full backups (JSON with optional passphrase-encrypted names), and FileProvider sharing.
 */
class VCardRepository(private val context: Context) {

    fun buildVCardString(contacts: List<ContactItem>, exportEncryptedNames: Boolean = false): String {
        val sb = StringBuilder()
        contacts.forEach { contact ->
            val exportedName = if (exportEncryptedNames && contact.isEncrypted) {
                contact.rawSystemName
            } else {
                contact.displayName
            }
            sb.appendLine("BEGIN:VCARD")
            sb.appendLine("VERSION:3.0")
            sb.appendLine("FN;CHARSET=UTF-8:${escapeVCard(exportedName)}")
            sb.appendLine("N;CHARSET=UTF-8:${escapeVCard(exportedName)};;;;")
            contact.phoneNumbers.forEach { phone ->
                val type = when (phone.label) {
                    PhoneLabel.MOBILE -> "CELL"
                    PhoneLabel.WORK -> "WORK"
                    PhoneLabel.HOME -> "HOME"
                    PhoneLabel.OTHER -> "VOICE"
                }
                sb.appendLine("TEL;TYPE=$type:${phone.number}")
            }
            contact.emails.forEach { email ->
                sb.appendLine("EMAIL:$email")
            }
            if (contact.organization.isNotBlank()) {
                sb.appendLine("ORG;CHARSET=UTF-8:${escapeVCard(contact.organization)}")
            }
            if (contact.address.isNotBlank()) {
                sb.appendLine("ADR;CHARSET=UTF-8:;;${escapeVCard(contact.address)};;;;")
            }
            if (contact.notes.isNotBlank()) {
                sb.appendLine("NOTE;CHARSET=UTF-8:${escapeVCard(contact.notes)}")
            }
            sb.appendLine("END:VCARD")
        }
        return sb.toString()
    }

    suspend fun writeVCardToUri(
        uri: Uri,
        contacts: List<ContactItem>,
        exportEncryptedNames: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val content = buildVCardString(contacts, exportEncryptedNames)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun shareContactsAsVCard(
        contacts: List<ContactItem>,
        fileName: String = "daftar_contacts.vcf",
        exportEncryptedNames: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeText(buildVCardString(contacts, exportEncryptedNames), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/x-vcard"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "مشاركة ملف جهات الاتصال (.vcf)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Throwable) {
            false
        }
    }

    data class ParsedVCardContact(
        val name: String,
        val phones: List<PhoneNumberEntry>,
        val email: String,
        val org: String,
        val address: String,
        val notes: String
    )

    suspend fun parseVCardFromUri(uri: Uri): List<ParsedVCardContact> = withContext(Dispatchers.IO) {
        val text = try {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                .orEmpty()
        } catch (_: Throwable) {
            return@withContext emptyList()
        }
        parseVCardText(text)
    }

    fun parseVCardText(text: String): List<ParsedVCardContact> {
        val cards = text.split(Regex("(?i)BEGIN:VCARD"))
        val result = mutableListOf<ParsedVCardContact>()

        for (rawCard in cards) {
            if (!rawCard.contains("END:VCARD", ignoreCase = true)) continue
            val unfolded = rawCard.replace(Regex("\\r?\\n[ \\t]"), "")
            val lines = unfolded.lines()

            var name = ""
            val phones = mutableListOf<PhoneNumberEntry>()
            var email = ""
            var org = ""
            var address = ""
            var notes = ""

            for (line in lines) {
                val colonIdx = line.indexOf(':')
                if (colonIdx <= 0) continue
                val keyPart = line.substring(0, colonIdx).uppercase()
                val valuePart = line.substring(colonIdx + 1).trim()
                if (valuePart.isEmpty()) continue

                when {
                    keyPart.startsWith("FN") -> name = unescapeVCard(valuePart)
                    keyPart.startsWith("N;") || keyPart == "N" -> {
                        if (name.isEmpty()) {
                            name = valuePart.split(';').filter { it.isNotBlank() }.joinToString(" ")
                        }
                    }
                    keyPart.startsWith("TEL") -> {
                        val label = when {
                            keyPart.contains("WORK") -> PhoneLabel.WORK
                            keyPart.contains("HOME") -> PhoneLabel.HOME
                            keyPart.contains("CELL") -> PhoneLabel.MOBILE
                            else -> PhoneLabel.OTHER
                        }
                        phones.add(PhoneNumberEntry(valuePart, label, phones.isEmpty()))
                    }
                    keyPart.startsWith("EMAIL") && email.isEmpty() -> email = valuePart
                    keyPart.startsWith("ORG") && org.isEmpty() -> org = unescapeVCard(valuePart)
                    keyPart.startsWith("ADR") && address.isEmpty() -> {
                        address = valuePart.split(';').filter { it.isNotBlank() }.joinToString("، ")
                    }
                    keyPart.startsWith("NOTE") && notes.isEmpty() -> notes = unescapeVCard(valuePart)
                }
            }
            if (name.isNotBlank() || phones.isNotEmpty()) {
                result.add(
                    ParsedVCardContact(
                        name = name.ifBlank { phones.first().number },
                        phones = phones,
                        email = email,
                        org = org,
                        address = address,
                        notes = notes
                    )
                )
            }
        }
        return result
    }

    suspend fun exportFullBackupJson(
        uri: Uri,
        contacts: List<ContactItem>,
        passphrase: String
    ): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            val root = JSONObject()
            root.put("format", "daftar_backup_v1")
            root.put("exportedAt", System.currentTimeMillis())
            root.put("encrypted", passphrase.isNotBlank())
            val arr = JSONArray()
            contacts.forEach { c ->
                val obj = JSONObject()
                val nameValue = if (passphrase.isNotBlank()) {
                    ContactNameCrypto.encryptPortable(c.displayName, passphrase)
                } else {
                    c.displayName
                }
                obj.put("name", nameValue)
                obj.put("wasEncrypted", c.isEncrypted)
                obj.put("isFavorite", c.isFavorite)
                obj.put("email", c.emails.firstOrNull().orEmpty())
                obj.put("address", c.address)
                obj.put("org", c.organization)
                obj.put("notes", c.notes)
                obj.put("groups", JSONArray(c.groups.toList()))
                val phonesArr = JSONArray()
                c.phoneNumbers.forEach { p ->
                    phonesArr.put(JSONObject().put("number", p.number).put("label", p.label.name))
                }
                obj.put("phones", phonesArr)
                arr.put(obj)
            }
            root.put("contacts", arr)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun importFullBackupJson(
        uri: Uri,
        passphrase: String
    ): Pair<Boolean, List<ParsedVCardContact>> = withContext(Dispatchers.IO) {
        return@withContext try {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }.orEmpty()
            val root = JSONObject(raw)
            val encrypted = root.optBoolean("encrypted", false)
            if (encrypted && passphrase.isBlank()) {
                return@withContext false to emptyList()
            }
            val arr = root.optJSONArray("contacts") ?: JSONArray()
            val list = mutableListOf<ParsedVCardContact>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val rawName = obj.optString("name")
                val name = if (encrypted) {
                    ContactNameCrypto.decryptPortable(rawName, passphrase)
                        ?: return@withContext false to emptyList()
                } else rawName

                val phonesArr = obj.optJSONArray("phones") ?: JSONArray()
                val phones = mutableListOf<PhoneNumberEntry>()
                for (j in 0 until phonesArr.length()) {
                    val pObj = phonesArr.getJSONObject(j)
                    val label = runCatching { PhoneLabel.valueOf(pObj.optString("label")) }
                        .getOrDefault(PhoneLabel.MOBILE)
                    phones.add(PhoneNumberEntry(pObj.optString("number"), label, j == 0))
                }
                list.add(
                    ParsedVCardContact(
                        name = name,
                        phones = phones,
                        email = obj.optString("email"),
                        org = obj.optString("org"),
                        address = obj.optString("address"),
                        notes = obj.optString("notes")
                    )
                )
            }
            true to list
        } catch (_: Throwable) {
            false to emptyList()
        }
    }

    private fun escapeVCard(text: String): String =
        text.replace("\\", "\\\\").replace("\n", "\\n").replace(";", "\\;").replace(",", "\\,")

    private fun unescapeVCard(text: String): String =
        text.replace("\\n", "\n").replace("\\;", ";").replace("\\,", ",").replace("\\\\", "\\")
}
