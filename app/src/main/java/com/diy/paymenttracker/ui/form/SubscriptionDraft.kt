package com.diy.paymenttracker.ui.form

import com.diy.paymenttracker.domain.CurrencyCatalog
import com.diy.paymenttracker.domain.IntervalPhrase
import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Money
import com.diy.paymenttracker.domain.Subscription
import java.time.LocalDate

/**
 * The editable form state, kept free of Android so every validation rule is unit-testable.
 * [canSave] is the single source of truth for REQ-05, REQ-06 and REQ-07.
 */
data class SubscriptionDraft(
    val name: String = "",
    val amountText: String = "",
    val currency: String = CurrencyCatalog.defaultCurrencyCode(),
    val intervalUnit: IntervalUnit = IntervalUnit.MONTH,
    val intervalCountText: String = "1",
    val firstPaymentDate: LocalDate = LocalDate.now(),
) {

    /** A whole number of one or more, or null when the text is anything else. */
    val intervalCount: Int?
        get() = intervalCountText.trim()
            .takeIf(COUNT_TEXT::matches)
            ?.toIntOrNull()
            ?.takeIf { it >= 1 }

    /** Integer minor units, or null when the text is not an exact amount in [currency]. */
    val amountMinor: Long?
        get() = Money.parseMinorUnits(amountText, currency)

    val isNameValid: Boolean
        get() = name.isNotBlank()

    val isAmountValid: Boolean
        get() = (amountMinor ?: 0L) > 0L

    val isIntervalValid: Boolean
        get() = intervalCount != null

    val canSave: Boolean
        get() = isNameValid && isAmountValid && isIntervalValid

    /** "раз в месяц" / "каждые 30 дней" for the current unit and count. */
    val intervalPhrase: String
        get() = intervalCount?.let { IntervalPhrase.phrase(intervalUnit, it) }.orEmpty()

    /** Plural noun shown after the count input ("дней", "месяцев"). */
    val intervalNounHint: String
        get() = IntervalPhrase.unitNoun(intervalUnit, intervalCount ?: 1)

    fun toSubscription(): Subscription? {
        if (!canSave) return null
        return Subscription(
            name = name.trim(),
            amountMinor = requireNotNull(amountMinor),
            currency = currency,
            intervalUnit = intervalUnit,
            intervalCount = requireNotNull(intervalCount),
            firstPaymentDate = firstPaymentDate,
        )
    }

    companion object {
        private val COUNT_TEXT = Regex("""^\d+$""")
    }
}

data class NewSubscriptionUiState(
    val draft: SubscriptionDraft = SubscriptionDraft(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
) {
    val canSave: Boolean
        get() = draft.canSave && !isSaving
}
