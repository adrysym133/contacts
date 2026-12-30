package phone.alidrisi.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DaftarDao {
    // Blocked Numbers
    @Query("SELECT * FROM blocked_numbers ORDER BY createdAt DESC")
    fun observeBlockedNumbers(): Flow<List<BlockedNumberEntity>>

    @Query("SELECT * FROM blocked_numbers")
    suspend fun getAllBlockedNumbers(): List<BlockedNumberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedNumber(item: BlockedNumberEntity)

    @Query("DELETE FROM blocked_numbers WHERE normalizedNumber = :normalized")
    suspend fun deleteBlockedNumber(normalized: String)

    // Custom Groups
    @Query("SELECT * FROM custom_groups ORDER BY isBuiltIn DESC, name ASC")
    fun observeGroups(): Flow<List<CustomGroupEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroup(group: CustomGroupEntity)

    @Query("DELETE FROM custom_groups WHERE name = :name AND isBuiltIn = 0")
    suspend fun deleteGroup(name: String)

    // Contact Local Metadata (favorites, group assignments, encrypted alias vault backup)
    @Query("SELECT * FROM contact_meta")
    fun observeContactMeta(): Flow<List<ContactMetaEntity>>

    @Query("SELECT * FROM contact_meta")
    suspend fun getAllContactMeta(): List<ContactMetaEntity>

    @Query("SELECT * FROM contact_meta WHERE contactId = :contactId LIMIT 1")
    suspend fun getContactMeta(contactId: Long): ContactMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContactMeta(meta: ContactMetaEntity)

    @Query("DELETE FROM contact_meta WHERE contactId = :contactId")
    suspend fun deleteContactMeta(contactId: Long)

    // Call Notes
    @Query("SELECT * FROM call_notes")
    fun observeCallNotes(): Flow<List<CallNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCallNote(note: CallNoteEntity)
}
