package site.hisaab.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** The last good answer from one endpoint, exactly as the server sent it. */
@Entity(tableName = "cached")
data class Cached(@PrimaryKey val path: String, val json: String, val savedAt: Long)

/**
 * Something the user made that the server may not have yet. Kept until the server confirms it or
 * the user discards it: a rejected entry stays, with the reason, rather than vanishing.
 */
@Entity(tableName = "outbox")
data class Pending(
  @PrimaryKey val id: String,
  val kind: String,
  val path: String,
  val body: String,
  val groupId: String,
  /** The expense a comment belongs to. */
  val parentId: String?,
  val title: String,
  val amountMinor: Long,
  val currency: String,
  val createdAt: Long,
  val attempts: Int = 0,
  val failure: String? = null,
) {
  companion object {
    const val EXPENSE = "expense"
    const val PAYMENT = "payment"
    const val COMMENT = "comment"
  }
}

@Dao
interface StoreDao {
  @Query("SELECT * FROM cached WHERE path = :path") fun observe(path: String): Flow<Cached?>

  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(entry: Cached)

  @Query("DELETE FROM cached WHERE path = :path") suspend fun forget(path: String)

  @Query("DELETE FROM cached WHERE path LIKE :prefix || '%'") suspend fun forgetUnder(prefix: String)

  @Query("DELETE FROM cached") suspend fun clearCache()

  @Query("SELECT * FROM outbox ORDER BY createdAt") fun observeOutbox(): Flow<List<Pending>>

  @Query("SELECT * FROM outbox WHERE failure IS NULL ORDER BY createdAt") suspend fun unsent(): List<Pending>

  @Query("SELECT * FROM outbox WHERE id = :id") suspend fun pending(id: String): Pending?

  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun enqueue(entry: Pending)

  @Query("UPDATE outbox SET attempts = attempts + 1, failure = :failure WHERE id = :id")
  suspend fun markAttempt(id: String, failure: String?)

  @Query("UPDATE outbox SET attempts = 0, failure = NULL WHERE id = :id") suspend fun retry(id: String)

  @Query("DELETE FROM outbox WHERE id = :id") suspend fun remove(id: String)

  @Query("DELETE FROM outbox") suspend fun clearOutbox()
}

@Database(entities = [Cached::class, Pending::class], version = 1)
abstract class StoreDatabase : RoomDatabase() {
  abstract fun dao(): StoreDao
}
