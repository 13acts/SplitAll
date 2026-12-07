package com.splitall.app.data.db

import androidx.room.TypeConverter
import com.splitall.app.data.model.ExpenseCategory
import com.splitall.app.data.model.SplitMethod

class Converters {
    @TypeConverter
    fun fromSplitMethod(method: SplitMethod): String = method.name

    @TypeConverter
    fun toSplitMethod(value: String): SplitMethod =
        try {
            SplitMethod.valueOf(value)
        } catch (_: IllegalArgumentException) {
            SplitMethod.EQUAL
        }

    @TypeConverter
    fun fromCategory(category: ExpenseCategory): String = category.name

    @TypeConverter
    fun toCategory(value: String): ExpenseCategory =
        try {
            ExpenseCategory.valueOf(value)
        } catch (_: IllegalArgumentException) {
            ExpenseCategory.OTHER
        }
}
