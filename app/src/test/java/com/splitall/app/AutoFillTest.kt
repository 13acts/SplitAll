package com.splitall.app

import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.model.SplitMethod
import com.splitall.app.engine.Money
import com.splitall.app.ui.expense.ExpenseEditUiState
import com.splitall.app.ui.expense.withPayerAutoFill
import com.splitall.app.ui.expense.withSplitAutoFill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoFillTest {

    private fun member(id: Long) = MemberEntity(
        id = id,
        groupId = 1L,
        name = "Member $id",
        colorArgb = 0xFF000000,
    )

    private fun baseState(
        amount: String = "30",
        method: SplitMethod = SplitMethod.EXACT,
        participants: Set<Long> = setOf(1L, 2L, 3L),
        shareValues: Map<Long, String> = emptyMap(),
    ) = ExpenseEditUiState(
        loading = false,
        members = listOf(member(1L), member(2L), member(3L)),
        amountText = amount,
        participants = participants,
        splitMethod = method,
        shareValues = shareValues,
    )

    @Test
    fun `exact split fills the last participant with the remainder`() {
        val state = baseState(shareValues = mapOf(1L to "10"))
        val result = state.withSplitAutoFill(editedId = 1L)

        assertEquals(2000L, Money.parseToMinor(result.shareValues[3L].orEmpty()))
        assertEquals(3L, result.autoFilledShareId)
        assertEquals(1, result.autoFillTick)
    }

    @Test
    fun `editing the last field clears the auto-fill marker`() {
        val state = baseState(shareValues = mapOf(1L to "10", 3L to "20"))
        val result = state.withSplitAutoFill(editedId = 3L)

        assertEquals("20", result.shareValues[3L])
        assertNull(result.autoFilledShareId)
    }

    @Test
    fun `exact split does not overwrite when the others exceed the total`() {
        val state = baseState(shareValues = mapOf(1L to "20", 2L to "20"))
        val result = state.withSplitAutoFill(editedId = 1L)

        assertEquals(mapOf(1L to "20", 2L to "20"), result.shareValues)
        assertNull(result.autoFilledShareId)
    }

    @Test
    fun `percent split fills the last participant to 100 percent`() {
        val state = baseState(
            amount = "100",
            method = SplitMethod.PERCENT,
            shareValues = mapOf(1L to "40", 2L to "30"),
        )
        val result = state.withSplitAutoFill(editedId = 2L)

        assertEquals(3000L, Money.parsePercentToBp(result.shareValues[3L].orEmpty()))
        assertEquals(3L, result.autoFilledShareId)
    }

    @Test
    fun `percent split allows a zero remainder`() {
        val state = baseState(
            amount = "100",
            method = SplitMethod.PERCENT,
            shareValues = mapOf(1L to "60", 2L to "40"),
        )
        val result = state.withSplitAutoFill(editedId = 2L)

        assertEquals(0L, Money.parsePercentToBp(result.shareValues[3L].orEmpty()))
        assertEquals(3L, result.autoFilledShareId)
    }

    @Test
    fun `percent split does not fill when over 100 percent`() {
        val state = baseState(
            amount = "100",
            method = SplitMethod.PERCENT,
            shareValues = mapOf(1L to "60", 2L to "50"),
        )
        val result = state.withSplitAutoFill(editedId = 1L)

        assertEquals(mapOf(1L to "60", 2L to "50"), result.shareValues)
        assertNull(result.autoFilledShareId)
    }

    @Test
    fun `equal split is never auto-filled`() {
        val state = baseState(method = SplitMethod.EQUAL)
        val result = state.withSplitAutoFill(editedId = 1L)

        assertEquals(emptyMap<Long, String>(), result.shareValues)
        assertNull(result.autoFilledShareId)
    }

    @Test
    fun `last payer receives the remaining amount`() {
        val state = baseState(amount = "30").copy(
            multiplePayers = true,
            payerAmounts = mapOf(1L to "10"),
        )
        val result = state.withPayerAutoFill(editedId = 1L)

        assertEquals(2000L, Money.parseToMinor(result.payerAmounts[3L].orEmpty()))
        assertEquals(3L, result.autoFilledPayerId)
        assertEquals(1, result.autoFillTick)
    }

    @Test
    fun `editing the last payer clears its auto-fill marker`() {
        val state = baseState(amount = "30").copy(
            multiplePayers = true,
            payerAmounts = mapOf(1L to "10", 3L to "20"),
            autoFilledPayerId = 3L,
        )
        val result = state.withPayerAutoFill(editedId = 3L)

        assertNull(result.autoFilledPayerId)
    }

    @Test
    fun `payer auto-fill is skipped when the total is missing`() {
        val state = baseState(amount = "").copy(
            multiplePayers = true,
            payerAmounts = mapOf(1L to "10"),
        )
        val result = state.withPayerAutoFill(editedId = 1L)

        assertEquals(mapOf(1L to "10"), result.payerAmounts)
        assertNull(result.autoFilledPayerId)
    }
}
