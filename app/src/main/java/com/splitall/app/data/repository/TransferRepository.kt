package com.splitall.app.data.repository

import androidx.room.withTransaction
import com.splitall.app.data.db.SplitAllDatabase
import com.splitall.app.data.db.entity.TransferEntity
import kotlinx.coroutines.flow.Flow

class TransferRepository(private val db: SplitAllDatabase) {

    fun observeTransfers(groupId: Long): Flow<List<TransferEntity>> =
        db.transferDao().observeForGroup(groupId)

    suspend fun getTransfers(groupId: Long): List<TransferEntity> =
        db.transferDao().getForGroup(groupId)

    suspend fun addTransfer(
        groupId: Long,
        fromMemberId: Long,
        toMemberId: Long,
        amountMinor: Long,
        dateEpochDay: Long,
        note: String = "",
    ): Long = db.transferDao().insert(
        TransferEntity(
            groupId = groupId,
            fromMemberId = fromMemberId,
            toMemberId = toMemberId,
            amountMinor = amountMinor,
            dateEpochDay = dateEpochDay,
            note = note,
        )
    )

    suspend fun addTransfers(transfers: List<TransferEntity>): List<Long> {
        if (transfers.isEmpty()) return emptyList()
        return db.withTransaction { db.transferDao().insertAll(transfers) }
    }

    suspend fun deleteTransfer(transferId: Long) = db.transferDao().deleteById(transferId)

    suspend fun deleteTransfers(transferIds: List<Long>) {
        if (transferIds.isEmpty()) return
        db.withTransaction { transferIds.forEach { db.transferDao().deleteById(it) } }
    }
}
