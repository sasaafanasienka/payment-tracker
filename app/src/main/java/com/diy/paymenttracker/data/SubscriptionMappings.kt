package com.diy.paymenttracker.data

import com.diy.paymenttracker.domain.IntervalUnit
import com.diy.paymenttracker.domain.Subscription
import java.time.LocalDate

internal fun SubscriptionEntity.toDomain(): Subscription = Subscription(
    id = id,
    name = name,
    amountMinor = amountMinor,
    currency = currency,
    intervalUnit = IntervalUnit.valueOf(intervalUnit),
    intervalCount = intervalCount,
    firstPaymentDate = LocalDate.parse(firstPaymentDate),
)

internal fun Subscription.toEntity(): SubscriptionEntity = SubscriptionEntity(
    id = id,
    name = name,
    amountMinor = amountMinor,
    currency = currency,
    intervalUnit = intervalUnit.name,
    intervalCount = intervalCount,
    firstPaymentDate = firstPaymentDate.toString(),
)
