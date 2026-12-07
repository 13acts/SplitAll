package com.splitall.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.splitall.app.data.db.dao.ExpenseDao
import com.splitall.app.data.db.dao.GroupDao
import com.splitall.app.data.db.dao.MemberDao
import com.splitall.app.data.db.dao.TransferDao
import com.splitall.app.data.db.entity.ExpenseEntity
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.db.entity.PaymentEntity
import com.splitall.app.data.db.entity.ShareEntity
import com.splitall.app.data.db.entity.TransferEntity

@Database(
    entities = [
        GroupEntity::class,
        MemberEntity::class,
        ExpenseEntity::class,
        PaymentEntity::class,
        ShareEntity::class,
        TransferEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class SplitAllDatabase : RoomDatabase() {
    abstract fun groupDao(): GroupDao
    abstract fun memberDao(): MemberDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun transferDao(): TransferDao

    companion object {
        /** Adds the transfers table; existing groups and expenses are untouched. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `transfers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `groupId` INTEGER NOT NULL,
                        `fromMemberId` INTEGER NOT NULL,
                        `toMemberId` INTEGER NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`groupId`) REFERENCES `groups`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`fromMemberId`) REFERENCES `members`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`toMemberId`) REFERENCES `members`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_groupId` ON `transfers` (`groupId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_fromMemberId` ON `transfers` (`fromMemberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_toMemberId` ON `transfers` (`toMemberId`)")
            }
        }

        /** Adds an optional time of day to expenses; existing rows stay date-only. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `timeMinutesOfDay` INTEGER")
            }
        }

        fun build(context: Context): SplitAllDatabase =
            Room.databaseBuilder(context, SplitAllDatabase::class.java, "splitall.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
