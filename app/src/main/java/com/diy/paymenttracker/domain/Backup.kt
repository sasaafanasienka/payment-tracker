package com.diy.paymenttracker.domain

/**
 * One whole backup document, parsed and validated: the settings that matter (the base currency,
 * REQ-35) and every subscription (REQ-41).
 *
 * The type exists so that only a document that passed every check can reach the database: the
 * importer parses the file into a [Backup] first and writes nothing until it holds one (REQ-42).
 */
data class Backup(
    val baseCurrency: String,
    val subscriptions: List<Subscription>,
)

/**
 * A file that is not a valid export, carrying the sentence the user is shown (REQ-42).
 *
 * Messages are Russian and name the defect and the row: `Подписка 2: сумма (amountMinor) должна
 * быть целым числом минорных единиц`. No stack trace and no JSON library wording reaches a user.
 */
class BackupFormatException(override val message: String) : Exception(message)
