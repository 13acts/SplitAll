package com.splitall.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.splitall.app.data.db.dao.ExpenseDao
import com.splitall.app.data.db.dao.GroupDao
import com.splitall.app.data.db.dao.MemberDao
import com.splitall.app.data.db.entity.ExpenseEntity
import com.splitall.app.data.db.entity.GroupEntity
import com.splitall.app.data.db.entity.MemberEntity
import com.splitall.app.data.db.entity.PaymentEntity
import com.splitall.app.data.db.entity.ShareEntity

@Database(
    entities = [
        GroupEntity::class,
        MemberEntity::class,
        ExpenseEntity::class,
        PaymentEntity::class,
        ShareEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class SplitAllDatabase : RoomDatabase() {
    abstract fun groupDao(): GroupDao
    abstract fun memberDao(): MemberDao
    abstract fun expenseDao(): ExpenseDao

    companion object {
        fun build(context: Context): SplitAllDatabase =
            Room.databaseBuilder(context, SplitAllDatabase::class.java, "splitall.db")
                .build()
    }
}
