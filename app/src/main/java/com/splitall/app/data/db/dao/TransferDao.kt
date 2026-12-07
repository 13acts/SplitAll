package com.splitall.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.splitall.app.data.db.entity.TransferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {

    @Query("SELECT * FROM transfers WHERE groupId = :groupId ORDER BY dateEpochDay DESC, createdAt DESC")
    fun observeForGroup(groupId: Long): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfers WHERE groupId = :groupId ORDER BY dateEpochDay DESC, createdAt DESC")
    suspend fun getForGroup(groupId: Long): List<TransferEntity>

    @Query("SELECT * FROM transfers ORDER BY id")
    suspend fun getAllOnce(): List<TransferEntity>

    @Insert
    suspend fun insert(transfer: TransferEntity): Long

    @Insert
    suspend fun insertAll(transfers: List<TransferEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplacing(transfers: List<TransferEntity>)

    @Query("DELETE FROM transfers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transfers")
    suspend fun clearAll()
}
