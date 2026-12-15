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
 *
 * The same draft serves both modes: [subscriptionId] is null while adding, and carries the stored
 * row's id while editing, so [toSubscription] answers one record shape for `@Insert` and `@Update`
 * alike (REQ-01, REQ-03).
 */
data class SubscriptionDraft(
    val name: String = "",
    val amountText: String = "",
    val currency: String = CurrencyCatalog.defaultCurrencyCode(),
    val intervalUnit: IntervalUnit = IntervalUnit.MONTH,
    val intervalCountText: String = "1",
    val firstPaymentDate: LocalDate = LocalDate.now(),
    val subscriptionId: Long? = null,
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
            id = subscriptionId ?: 0L,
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

        /**
         * The same six fields read back from a stored row, so the form opens pre-filled (REQ-01)
         * without a second draft type or a second validation path. The amount goes through the
         * app's own money format: 1399 USD -> "13,99", which parses back to 1399 (INV-1).
         */
        fun from(subscription: Subscription): SubscriptionDraft = SubscriptionDraft(
            name = subscription.name,
            amountText = Money.formatAmount(subscription.amountMinor, subscription.currency),
            currency = subscription.currency,
            intervalUnit = subscription.intervalUnit,
            intervalCountText = subscription.intervalCount.toString(),
            firstPaymentDate = subscription.firstPaymentDate,
            subscriptionId = subscription.id,
        )
    }
}

data class NewSubscriptionUiState(
    val draft: SubscriptionDraft = SubscriptionDraft(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isSaved: Boolean = false,
    /** True while the form holds a stored row, so the screen says "edit" instead of "new". */
    val isEditing: Boolean = false,
    /** True while the stored row is being read; saving waits for it. */
    val isLoading: Boolean = false,
    /**
     * The stored row's name, captured when the form opened it. The delete confirmation names this
     * record, so an unsaved rename in the field never renames the row the dialog is about (REQ-02).
     */
    val storedName: String? = null,
    /** True while the delete confirmation is on screen (REQ-02). */
    val isDeleteDialogVisible: Boolean = false,
    /** True while the delete is being written; the confirmation is already closed. */
    val isDeleting: Boolean = false,
    /** True once the record is gone, so the app returns to the list (REQ-05). */
    val isDeleted: Boolean = false,
    /**
     * True when the initial read threw. The reason lives in the state, not beside it, so a failed
     * load keeps save disabled and every reducer run sees the same value (REQ-11).
     */
    val loadFailed: Boolean = false,
    /**
     * True once the stored row is known to be gone: the initial read returned null, or an update
     * or delete reported [com.diy.paymenttracker.data.SubscriptionGoneException]. The outcome is
     * terminal — save and delete stay disabled, because retrying cannot bring the row back.
     */
    val rowGone: Boolean = false,
) {
    val canSave: Boolean
        get() = draft.canSave &&
            !isSaving &&
            !isLoading &&
            !isDeleting &&
            !loadFailed &&
            !rowGone

    /**
     * The one leave policy: back waits while the initial read or either write is in flight, so
     * LOAD_ERROR, SAVE_ERROR and DELETE_ERROR always have somewhere to appear.
     */
    val canLeave: Boolean
        get() = !isSaving && !isDeleting && !isLoading

    /** The delete surface exists only for a stored row that is still there. */
    val isDeleteAvailable: Boolean
        get() = isEditing && draft.subscriptionId != null && !rowGone

    /** The delete action's single enable rule; the widget only renders it. */
    val canDelete: Boolean
        get() = isDeleteAvailable && canLeave
}
