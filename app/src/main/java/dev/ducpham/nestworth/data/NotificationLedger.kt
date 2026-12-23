package dev.ducpham.nestworth.data

import android.content.Context
import androidx.room.*

object LedgerStatus {
    const val PENDING = "PENDING"     // recorded, not sent yet (e.g. sync not configured)
    const val RETRYING = "RETRYING"   // a send failed with a temporary error; WorkManager will retry
    const val SYNCED = "SYNCED"
    const val FAILED = "FAILED"       // permanent error (4xx other than auth/rate limit); manual retry only
}

@Entity(
    tableName = "notification_ledger",
    indices = [Index(value = ["eventUid"], unique = true), Index(value = ["status"])]
)
data class NotificationLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventUid: String,
    val packageName: String,
    val notificationKey: String,
    val sourceKind: String,          // APP | SMS | ZALO
    val bankCode: String,
    val title: String,
    val text: String,
    val hasAmount: Boolean,
    val postedAt: Long,
    /** Full notification snapshot (NotificationSnapshot) sent to the backend's analysis log. */
    val rawJson: String? = null,
    val status: String = LedgerStatus.PENDING,
    val attemptCount: Int = 0,
    val lastHttpCode: Int? = null,
    val lastError: String? = null,
    val syncedAt: Long? = null,
)

data class StatusCount(val status: String, val count: Int)

@Dao
interface NotificationLedgerDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: NotificationLedgerEntity): Long

    @Query("SELECT * FROM notification_ledger WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NotificationLedgerEntity?

    @Query("SELECT * FROM notification_ledger ORDER BY postedAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<NotificationLedgerEntity>

    @Query("SELECT id FROM notification_ledger WHERE status IN (:statuses) ORDER BY postedAt ASC LIMIT :limit")
    suspend fun getIdsByStatus(statuses: List<String>, limit: Int = 500): List<Long>

    @Query("SELECT status, COUNT(*) AS count FROM notification_ledger GROUP BY status")
    suspend fun countByStatus(): List<StatusCount>

    @Query("UPDATE notification_ledger SET status = 'SYNCED', attemptCount = attemptCount + 1, lastHttpCode = :code, lastError = NULL, syncedAt = :ts WHERE id = :id")
    suspend fun markSynced(id: Long, code: Int, ts: Long = System.currentTimeMillis())

    @Query("UPDATE notification_ledger SET status = :status, attemptCount = attemptCount + 1, lastHttpCode = :code, lastError = :err WHERE id = :id")
    suspend fun markError(id: Long, status: String, code: Int?, err: String)
}

@Database(entities = [NotificationLedgerEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun ledgerDao(): NotificationLedgerDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notification_ledger ADD COLUMN rawJson TEXT")
            }
        }
        fun getInstance(ctx: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(ctx.applicationContext, AppDatabase::class.java, "nestworth_wrapper.db")
                    .addMigrations(MIGRATION_1_2)
                    .build().also { INSTANCE = it }
            }
    }
}
