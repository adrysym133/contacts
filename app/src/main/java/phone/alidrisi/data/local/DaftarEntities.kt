package phone.alidrisi.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_numbers")
data class BlockedNumberEntity(
    @PrimaryKey val normalizedNumber: String,
    val displayNumber: String,
    val reason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_groups")
data class CustomGroupEntity(
    @PrimaryKey val name: String,
    val colorIndex: Int = 0,
    val isBuiltIn: Boolean = false
)

@Entity(tableName = "contact_meta")
data class ContactMetaEntity(
    @PrimaryKey val contactId: Long,
    val isFavoriteLocal: Boolean = false,
    val groupsCsv: String = "",
    val decryptedNameBackup: String = "",
    val rawEncryptedName: String = "",
    val lastUpdated: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_notes")
data class CallNoteEntity(
    @PrimaryKey val callLogId: Long,
    val phoneKey: String,
    val note: String,
    val updatedAt: Long = System.currentTimeMillis()
)
