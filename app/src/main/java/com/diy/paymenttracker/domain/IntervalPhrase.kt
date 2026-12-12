package com.diy.paymenttracker.domain

/**
 * Renders an interval as the human phrase the design system asks for ("раз в месяц",
 * "каждые 30 дней"). The phrase is derived from the unit and count, never from a day total.
 */
object IntervalPhrase {

    fun phrase(unit: IntervalUnit, count: Int): String {
        if (count <= 0) return ""
        return if (count == 1) {
            "раз в ${unit.singularPhrase}"
        } else {
            "каждые $count ${unitNoun(unit, count)}"
        }
    }

    /** Plural noun for the unit, agreeing with [count] ("2 дня", "5 дней", "21 день"). */
    fun unitNoun(unit: IntervalUnit, count: Int): String = when (unit) {
        IntervalUnit.DAY -> plural(count, "день", "дня", "дней")
        IntervalUnit.WEEK -> plural(count, "неделя", "недели", "недель")
        IntervalUnit.MONTH -> plural(count, "месяц", "месяца", "месяцев")
        IntervalUnit.YEAR -> plural(count, "год", "года", "лет")
    }

    private fun plural(count: Int, one: String, few: String, many: String): String {
        val mod100 = count % 100
        val mod10 = count % 10
        return when {
            mod100 in 11..14 -> many
            mod10 == 1 -> one
            mod10 in 2..4 -> few
            else -> many
        }
    }
}
