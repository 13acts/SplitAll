package com.splitall.app.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.splitall.app.data.model.ExpenseCategory
import com.splitall.app.data.model.SplitMethod

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val currency: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "members",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("groupId")],
)
data class MemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val name: String,
    val colorArgb: Long,
)

@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("groupId")],
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val description: String,
    val amountMinor: Long,
    val splitMethod: SplitMethod = SplitMethod.EQUAL,
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    /** LocalDate epoch day of when the expense happened. */
    val dateEpochDay: Long,
    /** Local time of day in minutes (0..1439), or null for date-only entries. */
    val timeMinutesOfDay: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Who paid how much for an expense. An expense can have several payers
 * (e.g. two people split the restaurant bill at the table).
 */
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = ExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("expenseId"), Index("memberId")],
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val expenseId: Long,
    val memberId: Long,
    val amountMinor: Long,
)

/**
 * Participation of a member in an expense. Which field carries the value
 * depends on the expense's [com.splitall.app.data.model.SplitMethod]:
 * - EXACT: [exactAmountMinor]
 * - SHARES: [weight]
 * - PERCENT: [percentBp] (100% = 10000)
 * - EQUAL: none (participation itself is enough)
 *
 * [exactAmountMinor] also stores the final rounded allocation for newly saved
 * expenses of every method. This remembers who received an uneven cent, so
 * future equal splits can rotate the rounding and exports keep the same split.
 * Legacy rows contain zero there outside EXACT and are recalculated on read.
 */
/**
 * A direct payment between two members, recorded when a debt is settled
 * (or when someone pays another member back outside of an expense).
 * It is not an expense: it moves money between balances without changing
 * how much was spent.
 */
@Entity(
    tableName = "transfers",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromMemberId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["toMemberId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("groupId"), Index("fromMemberId"), Index("toMemberId")],
)
data class TransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val fromMemberId: Long,
    val toMemberId: Long,
    val amountMinor: Long,
    val dateEpochDay: Long,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "shares",
    foreignKeys = [
        ForeignKey(
            entity = ExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("expenseId"), Index("memberId")],
)
data class ShareEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val expenseId: Long,
    val memberId: Long,
    val weight: Long = 1L,
    val exactAmountMinor: Long = 0L,
    val percentBp: Long = 0L,
)
