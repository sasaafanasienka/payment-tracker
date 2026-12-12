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
        IntervalUnit.DAY -> RussianPlurals.choice(count, "день", "дня", "дней")
        IntervalUnit.WEEK -> RussianPlurals.choice(count, "неделя", "недели", "недель")
        IntervalUnit.MONTH -> RussianPlurals.choice(count, "месяц", "месяца", "месяцев")
        IntervalUnit.YEAR -> RussianPlurals.choice(count, "год", "года", "лет")
    }
}
