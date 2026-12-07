package com.splitall.app.data.repository

import androidx.room.withTransaction
import com.splitall.app.data.db.SplitAllDatabase
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.db.GroupWithStats
import com.splitall.app.data.model.AvatarColors
import kotlinx.coroutines.flow.Flow

class GroupRepository(private val db: SplitAllDatabase) {

    fun observeGroups(): Flow<List<GroupWithStats>> = db.groupDao().observeAllWithStats()

    fun observeGroup(id: Long): Flow<GroupEntity?> = db.groupDao().observeById(id)

    fun observeMembers(groupId: Long): Flow<List<MemberEntity>> =
        db.memberDao().observeForGroup(groupId)

    suspend fun getGroup(id: Long): GroupEntity? = db.groupDao().getById(id)

    suspend fun getMembers(groupId: Long): List<MemberEntity> = db.memberDao().getForGroup(groupId)

    suspend fun createGroup(name: String, currency: String, memberNames: List<String>): Long {
        val trimmed = memberNames.map { it.trim() }.filter { it.isNotEmpty() }
        return db.withTransaction {
            val groupId = db.groupDao().insert(GroupEntity(name = name.trim(), currency = currency))
            db.memberDao().insertAll(
                trimmed.mapIndexed { index, memberName ->
                    MemberEntity(
                        groupId = groupId,
                        name = memberName,
                        colorArgb = AvatarColors.pick(index),
                    )
                }
            )
            groupId
        }
    }

    /**
     * Updates a group and its members. Members present in [members] with an
     * id are updated; without an id they are inserted; members missing from
     * the list are removed — but only if they are not referenced by any
     * expense, otherwise this returns false and nothing is written.
     */
    suspend fun updateGroup(
        group: GroupEntity,
        members: List<MemberEntity>,
    ): Boolean {
        val keptIds = members.map { it.id }.filter { it != 0L }
        val existingIds = db.memberDao().getForGroup(group.id).map { it.id }
        val removedIds = existingIds.filter { it !in keptIds }
        val usedIds = removedIds.filter { db.memberDao().countUsage(it) > 0 }
        if (usedIds.isNotEmpty()) return false

        db.withTransaction {
            db.groupDao().update(group)
            members.forEach { member ->
                if (member.id == 0L) {
                    db.memberDao().insert(member)
                } else {
                    db.memberDao().update(member)
                }
            }
            removedIds.forEach { db.memberDao().deleteById(it) }
        }
        return true
    }

    suspend fun deleteGroup(groupId: Long) = db.groupDao().deleteById(groupId)

    /** Adds one member with the next avatar color. Returns the new member id. */
    suspend fun addMember(groupId: Long, name: String): Long {
        val count = db.memberDao().getForGroup(groupId).size
        return db.memberDao().insert(
            MemberEntity(
                groupId = groupId,
                name = name.trim(),
                colorArgb = AvatarColors.pick(count),
            )
        )
    }

    suspend fun renameMember(memberId: Long, name: String) {
        val member = db.memberDao().getById(memberId) ?: return
        db.memberDao().update(member.copy(name = name.trim()))
    }

    suspend fun deleteMember(memberId: Long) = db.memberDao().deleteById(memberId)

    /** True if the member is referenced by payments, shares or transfers. */
    suspend fun isMemberInUse(memberId: Long): Boolean =
        db.memberDao().countUsage(memberId) > 0
}
