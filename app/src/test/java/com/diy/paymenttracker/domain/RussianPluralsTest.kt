package com.diy.paymenttracker.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** The count wording the calendar's summary line uses ("1 платёж", "4 платежа", "5 платежей"). */
class RussianPluralsTest {

    @Test
    fun `the payment count agrees with the number`() {
        assertEquals("1 платёж", RussianPlurals.payments(1))
        assertEquals("2 платежа", RussianPlurals.payments(2))
        assertEquals("4 платежа", RussianPlurals.payments(4))
        assertEquals("5 платежей", RussianPlurals.payments(5))
        assertEquals("11 платежей", RussianPlurals.payments(11))
        assertEquals("21 платёж", RussianPlurals.payments(21))
        assertEquals("0 платежей", RussianPlurals.payments(0))
    }
}
