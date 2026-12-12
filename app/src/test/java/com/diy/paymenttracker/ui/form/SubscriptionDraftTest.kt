package com.diy.paymenttracker.ui.form

import com.diy.paymenttracker.domain.IntervalUnit
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * REQ-05, REQ-06, REQ-07: the save action stays disabled unless the name, the amount and the
 * interval count are all valid. INV-1 and INV-3 hold because the draft only yields a
 * subscription whose amount is integer minor units and whose interval is unit plus count.
 */
class SubscriptionDraftTest {

    private val validDate = LocalDate.of(2026, 10, 15)

    private fun validDraft() = SubscriptionDraft(
        name = "Netflix",
        amountText = "13.99",
        currency = "USD",
        intervalUnit = IntervalUnit.MONTH,
        intervalCountText = "1",
        firstPaymentDate = validDate,
    )

    @Test
    fun `a filled draft can be saved and becomes the settled record shape`() {
        val draft = validDraft()
        assertTrue(draft.canSave)

        val subscription = requireNotNull(draft.toSubscription())
        assertEquals("Netflix", subscription.name)
        assertEquals(1399L, subscription.amountMinor)
        assertEquals("USD", subscription.currency)
        assertEquals(IntervalUnit.MONTH, subscription.intervalUnit)
        assertEquals(1, subscription.intervalCount)
        assertEquals(validDate, subscription.firstPaymentDate)
        assertEquals("13.99 USD", subscription.formattedAmount)
        assertEquals("раз в месяц", subscription.intervalPhrase)
    }

    @Test
    fun `an empty or blank name blocks save`() {
        assertFalse(validDraft().copy(name = "").canSave)
        assertFalse(validDraft().copy(name = "   ").canSave)
        assertNull(validDraft().copy(name = "").toSubscription())
    }

    @Test
    fun `a zero or negative amount blocks save`() {
        assertFalse(validDraft().copy(amountText = "0").canSave)
        assertFalse(validDraft().copy(amountText = "0.00").canSave)
        assertFalse(validDraft().copy(amountText = "-1.00").canSave)
        assertFalse(validDraft().copy(amountText = "").canSave)
    }

    @Test
    fun `an amount with more decimals than the currency blocks save`() {
        assertFalse(validDraft().copy(amountText = "1.999").canSave)
        assertFalse(validDraft().copy(amountText = "13.999").canSave)
    }

    @Test
    fun `a bad interval count blocks save`() {
        assertFalse(validDraft().copy(intervalCountText = "0").canSave)
        assertFalse(validDraft().copy(intervalCountText = "1.5").canSave)
        assertFalse(validDraft().copy(intervalCountText = "-3").canSave)
        assertFalse(validDraft().copy(intervalCountText = "").canSave)
    }

    @Test
    fun `every interval unit with a count of one is valid`() {
        IntervalUnit.entries.forEach { unit ->
            assertTrue(unit.name, validDraft().copy(intervalUnit = unit, intervalCountText = "1").canSave)
        }
    }

    @Test
    fun `the phrase follows the unit and count`() {
        assertEquals("раз в месяц", validDraft().intervalPhrase)
        assertEquals(
            "каждые 30 дней",
            validDraft().copy(intervalUnit = IntervalUnit.DAY, intervalCountText = "30").intervalPhrase,
        )
        assertEquals(
            "каждые 2 недели",
            validDraft().copy(intervalUnit = IntervalUnit.WEEK, intervalCountText = "2").intervalPhrase,
        )
        assertEquals(
            "каждые 3 года",
            validDraft().copy(intervalUnit = IntervalUnit.YEAR, intervalCountText = "3").intervalPhrase,
        )
    }

    @Test
    fun `commas and dots both read as the same amount`() {
        assertEquals(
            validDraft().copy(amountText = "13,99").amountMinor,
            validDraft().copy(amountText = "13.99").amountMinor,
        )
        assertEquals(1399L, validDraft().copy(amountText = "13,99").amountMinor)
    }

    @Test
    fun `the saved name is trimmed`() {
        assertEquals("Netflix", requireNotNull(validDraft().copy(name = "  Netflix ").toSubscription()).name)
    }

    @Test
    fun `an invalid draft never yields a subscription`() {
        assertNull(validDraft().copy(intervalCountText = "0").toSubscription())
        assertNull(validDraft().copy(amountText = "abc").toSubscription())
    }
}
