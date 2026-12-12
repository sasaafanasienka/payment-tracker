package com.diy.paymenttracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.diy.paymenttracker.data.transfer.SubscriptionTransferDao
import java.time.LocalDate

@Database(entities = [SubscriptionEntity::class], version = 1, exportSchema = true)
@TypeConverters(DateConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun subscriptionDao(): SubscriptionDao

    /**
     * Story 4's import surface. It reads and rewrites the same `subscriptions` table with plain
     * queries, so the schema is unchanged, the version stays 1, and `app/schemas/…/1.json` is
     * untouched — no migration is needed for export or import.
     */
    abstract fun subscriptionTransferDao(): SubscriptionTransferDao

    companion object {
        const val DATABASE_NAME = "payment-tracker.db"

        fun build(context: Context, name: String = DATABASE_NAME): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name).build()
    }
}

/** Keeps the date a plain ISO-8601 day, with no time and no time zone. */
class DateConverters {

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)
}
