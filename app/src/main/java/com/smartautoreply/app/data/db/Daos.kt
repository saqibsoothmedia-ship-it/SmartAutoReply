package com.smartautoreply.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ModeDao {
    @Query("SELECT * FROM modes")
    fun observeAll(): Flow<List<ModeEntity>>

    @Query("SELECT * FROM modes")
    suspend fun getAll(): List<ModeEntity>

    @Query("SELECT * FROM modes WHERE type = :type")
    suspend fun get(type: String): ModeEntity?

    @Query("SELECT * FROM modes WHERE isActive = 1")
    suspend fun getActive(): List<ModeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(modes: List<ModeEntity>)

    @Update
    suspend fun update(mode: ModeEntity)
}

@Dao
interface ContactRuleDao {
    @Query("SELECT * FROM contact_rules ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ContactRule>>

    @Query("SELECT * FROM contact_rules")
    suspend fun getAll(): List<ContactRule>

    @Insert
    suspend fun insert(rule: ContactRule): Long

    @Delete
    suspend fun delete(rule: ContactRule)
}

@Dao
interface ReplyLogDao {
    @Insert
    suspend fun insert(entry: ReplyLogEntry)

    @Query("SELECT * FROM reply_log ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ReplyLogEntry>>

    @Query("SELECT MAX(timestamp) FROM reply_log WHERE conversationKey = :key AND outcome IN ('REPLIED', 'CALL_REPLIED')")
    suspend fun lastReplyTime(key: String): Long?

    @Query("SELECT COUNT(*) FROM reply_log WHERE timestamp >= :since AND outcome IN ('REPLIED', 'CALL_REPLIED')")
    fun observeRepliesSince(since: Long): Flow<Int>

    @Query("DELETE FROM reply_log WHERE id NOT IN (SELECT id FROM reply_log ORDER BY timestamp DESC LIMIT :keep)")
    suspend fun prune(keep: Int)

    @Query("DELETE FROM reply_log")
    suspend fun clear()
}
