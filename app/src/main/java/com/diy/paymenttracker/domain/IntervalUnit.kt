package com.diy.paymenttracker.domain

/**
 * The unit half of a payment interval. INV-3: an interval is this unit plus a positive count,
 * never a day total — a month is not 30 days and "every 30 days" stays its own case.
 */
enum class IntervalUnit {
    DAY,
    WEEK,
    MONTH,
    YEAR;

    /** Singular accusative form used in "раз в ..." phrases. */
    val singularPhrase: String
        get() = when (this) {
            DAY -> "день"
            WEEK -> "неделю"
            MONTH -> "месяц"
            YEAR -> "год"
        }
}
