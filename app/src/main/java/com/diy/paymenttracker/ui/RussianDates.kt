package com.diy.paymenttracker.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Russian date surfaces, as the approved mockups write them ("12 октября 2026", "12 окт"). */
object RussianDates {

    private val locale: Locale = Locale.forLanguageTag("ru")
    private val fullFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", locale)
    private val shortFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", locale)

    fun full(date: LocalDate): String = fullFormatter.format(date)

    fun short(date: LocalDate): String = shortFormatter.format(date)
}
