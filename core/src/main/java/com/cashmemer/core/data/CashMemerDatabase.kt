package com.cashmemer.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.cashmemer.core.model.CurrencyRate
import com.cashmemer.core.model.Member
import com.cashmemer.core.model.Product
import com.cashmemer.core.model.Receipt

@Database(
    entities = [Receipt::class, Product::class, Member::class, CurrencyRate::class],
    version = 12,
    exportSchema = true,
)
abstract class CashMemerDatabase : RoomDatabase() {

    abstract fun receiptDao(): ReceiptDao
    abstract fun productDao(): ProductDao
    abstract fun memberDao(): MemberDao
    abstract fun currencyRateDao(): CurrencyRateDao

    companion object {
        const val NAME = "cashmemer.db"

        /** v1 -> v2: cash tendered and the coordinates behind the address. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE receipts ADD COLUMN cashGiven REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE receipts ADD COLUMN latitude REAL")
                db.execSQL("ALTER TABLE receipts ADD COLUMN longitude REAL")
            }
        }

        /** v2 -> v3: the issuing account, printed on page 2. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE receipts ADD COLUMN issuerName TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE receipts ADD COLUMN issuerEmail TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        /** v3 -> v4: marks made on the memo in the in-app viewer. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE receipts ADD COLUMN annotationsJson TEXT NOT NULL DEFAULT '[]'"
                )
            }
        }

        /** v4 -> v5: per-product tax rate. */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE products ADD COLUMN taxPercent REAL NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE receipts ADD COLUMN taxBreakdownJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE receipts ADD COLUMN extraFees REAL NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE receipts ADD COLUMN splitJson TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * v8 -> v9: when each receipt last changed, so cloud sync can merge two devices' edits instead of
         * one overwriting the other. Existing receipts start out stamped with their creation time.
         */
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE receipts ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE receipts SET updatedAt = createdAt")
            }
        }

        /** v9 -> v10: member edits participate in deterministic cross-device reconciliation. */
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE members ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE members SET updatedAt = createdAt")
            }
        }

        /** v10 -> v11: stable UUIDs for products and members while preserving local numeric IDs. */
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE members ADD COLUMN syncId TEXT NOT NULL DEFAULT ''")
                listOf("products", "members").forEach { table ->
                    db.query("SELECT id FROM $table").use { cursor ->
                        while (cursor.moveToNext()) {
                            val id = cursor.getLong(0)
                            val stable = java.util.UUID.randomUUID().toString()
                            db.execSQL("UPDATE $table SET syncId = ? WHERE id = ?", arrayOf(stable, id))
                        }
                    }
                }
            }
        }

        /** v11 -> v12: members can be archived. */
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE members ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var instance: CashMemerDatabase? = null

        fun get(context: Context): CashMemerDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CashMemerDatabase::class.java,
                    NAME,
                )
                    // Real migrations, not destructive fallback — a shop's
                    // history must survive an app update.
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { instance = it }
            }
    }
}
