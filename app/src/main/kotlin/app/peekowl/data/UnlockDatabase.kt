package app.peekowl.data

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

// The log is read and counted by time.
@Entity(tableName = "unlock_events", indices = [Index("at")])
data class UnlockEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long,
    val mode: String,
    /** The owner deleted the photo with the PIN; the unlock itself stays in the log. */
    @ColumnInfo(defaultValue = "0") val photoDeleted: Boolean = false,
)

@Dao
interface UnlockDao {
    @Insert
    suspend fun add(event: UnlockEvent)

    /** The latest 500 unlocks, plus every photo-mode one, so a photo never drops out of sight. */
    @Query(
        "SELECT * FROM unlock_events WHERE mode = 'PHOTO' " +
            "OR id IN (SELECT id FROM unlock_events ORDER BY at DESC LIMIT 500) ORDER BY at DESC",
    )
    fun latest(): Flow<List<UnlockEvent>>

    @Query("UPDATE unlock_events SET photoDeleted = 1 WHERE at = :at")
    suspend fun markPhotoDeleted(at: Long)

    @Query("SELECT COUNT(*) FROM unlock_events WHERE at > :since")
    suspend fun countSince(since: Long): Int

    @Query("DELETE FROM unlock_events")
    suspend fun clear()
}

@Database(
    entities = [UnlockEvent::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class UnlockDatabase : RoomDatabase() {
    abstract fun events(): UnlockDao

    companion object {
        @Volatile
        private var instance: UnlockDatabase? = null

        // Outlives any screen, so closing one right after a photo cannot drop its log row.
        private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun record(context: Context, event: UnlockEvent) {
            val app = context.applicationContext
            writes.launch { get(app).events().add(event) }
        }

        fun get(context: Context): UnlockDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder<UnlockDatabase>(context.applicationContext, "peekowl.db")
                .setDriver(AndroidSQLiteDriver())
                .build()
                .also { instance = it }
        }
    }
}
