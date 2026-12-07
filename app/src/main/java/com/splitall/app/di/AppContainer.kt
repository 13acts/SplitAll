package com.splitall.app.di

import android.content.Context
import com.splitall.app.data.db.SplitAllDatabase
import com.splitall.app.data.prefs.SettingsPreferences
import com.splitall.app.data.repository.ExpenseRepository
import com.splitall.app.data.repository.ExportRepository
import com.splitall.app.data.repository.GroupRepository
import com.splitall.app.data.repository.TransferRepository

/**
 * Simple manual dependency container — one instance per process,
 * owned by [com.splitall.app.SplitAllApp].
 */
class AppContainer(context: Context) {
    val database: SplitAllDatabase = SplitAllDatabase.build(context)
    val settings: SettingsPreferences = SettingsPreferences(context)
    val groupRepository: GroupRepository = GroupRepository(database)
    val expenseRepository: ExpenseRepository = ExpenseRepository(database)
    val transferRepository: TransferRepository = TransferRepository(database)
    val exportRepository: ExportRepository = ExportRepository(context, database)
}
