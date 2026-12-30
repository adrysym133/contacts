package phone.alidrisi.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BlockedNumberEntity::class,
        CustomGroupEntity::class,
        ContactMetaEntity::class,
        CallNoteEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DaftarDatabase : RoomDatabase() {
    abstract fun dao(): DaftarDao

    companion object {
        @Volatile
        private var INSTANCE: DaftarDatabase? = null

        fun getInstance(context: Context): DaftarDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DaftarDatabase::class.java,
                    "daftar_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
