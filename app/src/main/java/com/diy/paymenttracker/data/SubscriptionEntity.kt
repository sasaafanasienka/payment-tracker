package com.diy.paymenttracker.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * The stored subscription.
 *
 * Money is `INTEGER` minor units plus the ISO 4217 `TEXT` code (INV-1, INV-2). The interval is
 * a `TEXT` unit name plus an `INTEGER` count (INV-3), so "every 30 days" and "every month" are
 * different rows. The first payment date is stored as an ISO-8601 `TEXT` date, which keeps it
 * timezone-free and identical to the shape export will need.
 */
@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "amount_minor")
    val amountMinor: Long,
    @ColumnInfo(name = "currency")
    val currency: String,
    @ColumnInfo(name = "interval_unit")
    val intervalUnit: String,
    @ColumnInfo(name = "interval_count")
    val intervalCount: Int,
    @ColumnInfo(name = "first_payment_date")
    val firstPaymentDate: String,
)
