package app.peekowl.data

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.Transaction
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
) {
    val takesPhoto: Boolean get() = Mode.entries.any { it.name == mode && it.takesPhoto }
}

/** An app brought to the front after the unlock at [unlockAt]. The label outlives an uninstalled app. */
@Entity(tableName = "app_opens", primaryKeys = ["at", "packageName"], indices = [Index("unlockAt")])
data class AppOpen(val at: Long, val packageName: String, val label: String, val unlockAt: Long)

data class AppCount(val unlockAt: Long, val apps: Int)

@Dao
interface UnlockDao {
    @Insert
    suspend fun add(event: UnlockEvent)

    /** The latest 500 unlocks, plus every photo-mode one, so a photo never drops out of sight. */
    @Query(
        "SELECT * FROM unlock_events WHERE mode IN ('PHOTO', 'SILENT_PHOTO') " +
            "OR id IN (SELECT id FROM unlock_events ORDER BY at DESC LIMIT 500) ORDER BY at DESC",
    )
    fun latest(): Flow<List<UnlockEvent>>

    @Query("UPDATE unlock_events SET photoDeleted = 1 WHERE at = :at")
    suspend fun markPhotoDeleted(at: Long)

    @Query("SELECT COUNT(*) FROM unlock_events WHERE at > :since")
    suspend fun countSince(since: Long): Int

    @Query("SELECT MAX(at) FROM unlock_events WHERE at <= :until")
    suspend fun lastUnlock(until: Long): Long?

    @Query("SELECT at FROM unlock_events WHERE at >= :from ORDER BY at")
    suspend fun unlocksSince(from: Long): List<Long>

    /** The same stretch of history is read more than once, so known rows are skipped. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addApps(apps: List<AppOpen>)

    @Query("SELECT * FROM app_opens WHERE unlockAt = :unlockAt ORDER BY at")
    fun appsAfter(unlockAt: Long): Flow<List<AppOpen>>

    /** Every opened app across the latest 500 openings, newest first, for the app-log screen. */
    @Query("SELECT * FROM app_opens ORDER BY at DESC LIMIT 500")
    fun recentApps(): Flow<List<AppOpen>>

    /** Different apps per unlock, for the latest 500 unlocks. */
    @Query(
        "SELECT unlockAt, COUNT(DISTINCT packageName) AS apps FROM app_opens " +
            "WHERE unlockAt IN (SELECT at FROM unlock_events ORDER BY at DESC LIMIT 500) GROUP BY unlockAt",
    )
    fun appCounts(): Flow<List<AppCount>>

    @Transaction
    suspend fun clear() {
        clearUnlocks()
        clearApps()
    }

    @Query("DELETE FROM unlock_events")
    suspend fun clearUnlocks()

    @Query("DELETE FROM app_opens")
    suspend fun clearApps()
}

@Database(
    entities = [UnlockEvent::class, AppOpen::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
    ],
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
