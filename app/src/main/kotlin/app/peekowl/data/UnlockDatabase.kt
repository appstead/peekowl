package app.peekowl.data

import android.content.Context
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "unlock_events")
data class UnlockEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long,
    val mode: String,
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

    @Query("SELECT COUNT(*) FROM unlock_events WHERE at > :since")
    suspend fun countSince(since: Long): Int

    @Query("DELETE FROM unlock_events")
    suspend fun clear()
}

@Database(entities = [UnlockEvent::class], version = 1, exportSchema = false)
abstract class UnlockDatabase : RoomDatabase() {
    abstract fun events(): UnlockDao

    companion object {
        @Volatile
        private var instance: UnlockDatabase? = null

        fun get(context: Context): UnlockDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder<UnlockDatabase>(context.applicationContext, "peekowl.db")
                .setDriver(AndroidSQLiteDriver())
                .build()
                .also { instance = it }
        }
    }
}
