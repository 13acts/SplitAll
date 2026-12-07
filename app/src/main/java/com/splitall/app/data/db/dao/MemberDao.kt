package com.splitall.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.splitall.app.data.db.entity.MemberEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MemberDao {

    @Query("SELECT * FROM members WHERE groupId = :groupId ORDER BY id")
    fun observeForGroup(groupId: Long): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE groupId = :groupId ORDER BY id")
    suspend fun getForGroup(groupId: Long): List<MemberEntity>

    @Query("SELECT * FROM members WHERE id = :id")
    suspend fun getById(id: Long): MemberEntity?

    @Query("SELECT * FROM members ORDER BY id")
    suspend fun getAllOnce(): List<MemberEntity>

    @Insert
    suspend fun insert(member: MemberEntity): Long

    @Insert
    suspend fun insertAll(members: List<MemberEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplacing(members: List<MemberEntity>)

    @Update
    suspend fun update(member: MemberEntity)

    @Query("DELETE FROM members WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM members WHERE groupId = :groupId")
    suspend fun deleteForGroup(groupId: Long)

    @Query("DELETE FROM members")
    suspend fun clearAll()

    /** How many payments/shares/transfers reference this member; 0 means safe to delete. */
    @Query(
        """
        SELECT (SELECT COUNT(*) FROM payments WHERE memberId = :memberId)
             + (SELECT COUNT(*) FROM shares WHERE memberId = :memberId)
             + (SELECT COUNT(*) FROM transfers WHERE fromMemberId = :memberId OR toMemberId = :memberId)
        """
    )
    suspend fun countUsage(memberId: Long): Int
}
