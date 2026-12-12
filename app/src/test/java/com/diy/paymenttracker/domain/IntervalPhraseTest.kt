package com.diy.paymenttracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * REQ-08 plus INV-3: the phrase is built from the unit and the count, so "every month" and
 * "every 30 days" stay different phrases.
 */
class IntervalPhraseTest {

    @Test
    fun `the story's two examples read as the mockups write them`() {
        assertEquals("раз в месяц", IntervalPhrase.phrase(IntervalUnit.MONTH, 1))
        assertEquals("каждые 30 дней", IntervalPhrase.phrase(IntervalUnit.DAY, 30))
    }

    @Test
    fun `a count of one uses the singular phrase for its unit`() {
        assertEquals("раз в день", IntervalPhrase.phrase(IntervalUnit.DAY, 1))
        assertEquals("раз в неделю", IntervalPhrase.phrase(IntervalUnit.WEEK, 1))
        assertEquals("раз в месяц", IntervalPhrase.phrase(IntervalUnit.MONTH, 1))
        assertEquals("раз в год", IntervalPhrase.phrase(IntervalUnit.YEAR, 1))
    }

    @Test
    fun `days agree with the Russian plural rules`() {
        assertEquals("каждые 2 дня", IntervalPhrase.phrase(IntervalUnit.DAY, 2))
        assertEquals("каждые 5 дней", IntervalPhrase.phrase(IntervalUnit.DAY, 5))
        assertEquals("каждые 11 дней", IntervalPhrase.phrase(IntervalUnit.DAY, 11))
        assertEquals("каждые 21 день", IntervalPhrase.phrase(IntervalUnit.DAY, 21))
        assertEquals("каждые 22 дня", IntervalPhrase.phrase(IntervalUnit.DAY, 22))
        assertEquals("каждые 25 дней", IntervalPhrase.phrase(IntervalUnit.DAY, 25))
    }

    @Test
    fun `weeks months and years agree with the Russian plural rules`() {
        assertEquals("каждые 2 недели", IntervalPhrase.phrase(IntervalUnit.WEEK, 2))
        assertEquals("каждые 5 недель", IntervalPhrase.phrase(IntervalUnit.WEEK, 5))
        assertEquals("каждые 3 месяца", IntervalPhrase.phrase(IntervalUnit.MONTH, 3))
        assertEquals("каждые 12 месяцев", IntervalPhrase.phrase(IntervalUnit.MONTH, 12))
        assertEquals("каждые 2 года", IntervalPhrase.phrase(IntervalUnit.YEAR, 2))
        assertEquals("каждые 5 лет", IntervalPhrase.phrase(IntervalUnit.YEAR, 5))
    }

    @Test
    fun `a non-positive count has no phrase and does not crash`() {
        assertEquals("", IntervalPhrase.phrase(IntervalUnit.DAY, 0))
        assertEquals("", IntervalPhrase.phrase(IntervalUnit.MONTH, -3))
    }

    @Test
    fun `a month is not a day total`() {
        // INV-3: "every month" and "every 30 days" must stay different phrases.
        assertNotEquals(
            IntervalPhrase.phrase(IntervalUnit.MONTH, 1),
            IntervalPhrase.phrase(IntervalUnit.DAY, 30),
        )
        assertNotEquals(
            IntervalPhrase.phrase(IntervalUnit.YEAR, 1),
            IntervalPhrase.phrase(IntervalUnit.DAY, 365),
        )
        assertEquals("каждые 12 месяцев", IntervalPhrase.phrase(IntervalUnit.MONTH, 12))
        assertEquals("каждые 365 дней", IntervalPhrase.phrase(IntervalUnit.DAY, 365))
    }
}
