package com.splitall.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.GroupWithStats
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupDao {

    @Transaction
    @Query(
        """
        SELECT g.*,
            (SELECT COUNT(*) FROM expenses WHERE groupId = g.id) AS expenseCount,
            (SELECT COALESCE(SUM(amountMinor), 0) FROM expenses WHERE groupId = g.id) AS totalSpentMinor
        FROM groups g
        ORDER BY g.createdAt DESC
        """
    )
    fun observeAllWithStats(): Flow<List<GroupWithStats>>

    @Query("SELECT * FROM groups WHERE id = :id")
    fun observeById(id: Long): Flow<GroupEntity?>

    @Query("SELECT * FROM groups WHERE id = :id")
    suspend fun getById(id: Long): GroupEntity?

    @Query("SELECT * FROM groups ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<GroupEntity>

    @Insert
    suspend fun insert(group: GroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(groups: List<GroupEntity>)

    @Update
    suspend fun update(group: GroupEntity)

    @Query("DELETE FROM groups WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM groups")
    suspend fun clearAll()
}
