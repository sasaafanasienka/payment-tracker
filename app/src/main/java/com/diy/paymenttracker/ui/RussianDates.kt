package com.diy.paymenttracker.ui

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Russian date surfaces, as the approved mockups write them ("12 октября 2026", "12 окт"). */
object RussianDates {

    private val locale: Locale = Locale.forLanguageTag("ru")
    private val fullFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", locale)
    private val shortFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    private val monthTitleFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", locale)
    private val monthNameFormatter = DateTimeFormatter.ofPattern("LLLL", locale)
    private val numericFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    fun full(date: LocalDate): String = fullFormatter.format(date)

    fun short(date: LocalDate): String = shortFormatter.format(date)

    /** "12.12.2026" — the rate date, as the settings mockup prints it. */
    fun numeric(date: LocalDate): String = numericFormatter.format(date)

    /** "Октябрь 2026" — the hero card's caption. */
    fun monthTitle(month: YearMonth): String = capitalize(monthTitleFormatter.format(month))

    /** "Октябрь" — the calendar card's own heading. */
    fun monthName(month: YearMonth): String = capitalize(monthNameFormatter.format(month))

    private fun capitalize(value: String): String = value.replaceFirstChar { it.uppercase() }
}
