package com.pickle.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase

@Dao
interface CacheDao {
    @Query("select payload from snapshots where key = :key")
    suspend fun get(key: String): String?

    @Query("select * from snapshots")
    suspend fun all(): List<CacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: CacheEntity)

    @Query("delete from snapshots")
    suspend fun clear()
}

@Dao
interface OutboxDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: OutboxEntity)

    @Query("select * from outbox where conversationId = :conversationId order by createdAt")
    suspend fun forConversation(conversationId: String): List<OutboxEntity>

    @Query("select * from outbox order by createdAt")
    suspend fun all(): List<OutboxEntity>

    @Query("delete from outbox where id = :id")
    suspend fun delete(id: String)

    @Query("delete from outbox")
    suspend fun clear()
}

@Database(entities = [CacheEntity::class, OutboxEntity::class], version = 1, exportSchema = false)
abstract class PickleDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
    abstract fun outboxDao(): OutboxDao
}