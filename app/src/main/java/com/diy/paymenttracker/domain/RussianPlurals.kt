package com.diy.paymenttracker.domain

/**
 * Russian plural agreement for counted nouns ("1 платёж", "4 платежа", "5 платежей").
 * The same rule serves the interval phrase and the calendar's payment count.
 */
object RussianPlurals {

    /** Picks the form that agrees with [count]: 1 -> [one], 2..4 -> [few], else [many]. */
    fun choice(count: Int, one: String, few: String, many: String): String {
        val mod100 = count % 100
        val mod10 = count % 10
        return when {
            mod100 in 11..14 -> many
            mod10 == 1 -> one
            mod10 in 2..4 -> few
            else -> many
        }
    }

    /** "1 платёж", "4 платежа", "5 платежей". */
    fun payments(count: Int): String =
        "$count " + choice(count, "платёж", "платежа", "платежей")

    /** "1 подписка", "4 подписки", "5 подписок" — the export and import reports (REQ-45). */
    fun subscriptions(count: Int): String =
        "$count " + choice(count, "подписка", "подписки", "подписок")
}
