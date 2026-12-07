package com.splitall.app.data.db

import androidx.room.Embedded
import androidx.room.Relation
import com.splitall.app.data.db.entity.ExpenseEntity
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.db.entity.PaymentEntity
import com.splitall.app.data.db.entity.ShareEntity

/** An expense with its payer payments and participant shares. */
data class ExpenseWithDetails(
    @Embedded val expense: ExpenseEntity,
    @Relation(parentColumn = "id", entityColumn = "expenseId")
    val payments: List<PaymentEntity>,
    @Relation(parentColumn = "id", entityColumn = "expenseId")
    val shares: List<ShareEntity>,
)

/** A group with its members and aggregate stats for the groups list. */
data class GroupWithStats(
    @Embedded val group: GroupEntity,
    @Relation(parentColumn = "id", entityColumn = "groupId")
    val members: List<MemberEntity>,
    val expenseCount: Int,
    val totalSpentMinor: Long,
)
