package com.splitall.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.splitall.app.di.AppContainer
import com.splitall.app.ui.expense.ExpenseEditScreen
import com.splitall.app.ui.group.GroupDetailScreen
import com.splitall.app.ui.groupedit.GroupEditScreen
import com.splitall.app.ui.groups.GroupsScreen
import com.splitall.app.ui.members.MembersScreen
import com.splitall.app.ui.settings.SettingsScreen

object Routes {
    const val GROUPS = "groups"
    const val SETTINGS = "settings"

    const val GROUP_DETAIL = "group/{groupId}"
    fun groupDetail(groupId: Long) = "group/$groupId"

    const val MEMBERS = "members/{groupId}"
    fun members(groupId: Long) = "members/$groupId"

    const val GROUP_EDIT = "groupEdit/{groupId}"
    fun groupEdit(groupId: Long = NEW) = "groupEdit/$groupId"

    const val EXPENSE_EDIT = "expense/{groupId}/{expenseId}"
    fun expenseEdit(groupId: Long, expenseId: Long = NEW) = "expense/$groupId/$expenseId"

    const val NEW = -1L
}

@Composable
fun SplitAllNavHost(container: AppContainer) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.GROUPS) {
        composable(Routes.GROUPS) {
            GroupsScreen(
                onGroupClick = { groupId -> navController.navigate(Routes.groupDetail(groupId)) },
                onAddGroup = { navController.navigate(Routes.groupEdit()) },
                onEditGroup = { groupId -> navController.navigate(Routes.groupEdit(groupId)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
        composable(
            route = Routes.GROUP_EDIT,
            arguments = listOf(navArgument("groupId") { type = NavType.LongType }),
        ) { entry ->
            val groupId = entry.arguments?.getLong("groupId") ?: Routes.NEW
            GroupEditScreen(
                groupId = groupId,
                onDone = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.GROUP_DETAIL,
            arguments = listOf(navArgument("groupId") { type = NavType.LongType }),
        ) { entry ->
            val groupId = entry.arguments?.getLong("groupId") ?: return@composable
            GroupDetailScreen(
                groupId = groupId,
                onEditGroup = { navController.navigate(Routes.groupEdit(groupId)) },
                onAddExpense = { navController.navigate(Routes.expenseEdit(groupId)) },
                onEditExpense = { expenseId ->
                    navController.navigate(Routes.expenseEdit(groupId, expenseId))
                },
                onOpenMembers = { navController.navigate(Routes.members(groupId)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.MEMBERS,
            arguments = listOf(navArgument("groupId") { type = NavType.LongType }),
        ) { entry ->
            val groupId = entry.arguments?.getLong("groupId") ?: return@composable
            MembersScreen(
                groupId = groupId,
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.EXPENSE_EDIT,
            arguments = listOf(
                navArgument("groupId") { type = NavType.LongType },
                navArgument("expenseId") { type = NavType.LongType },
            ),
        ) { entry ->
            val groupId = entry.arguments?.getLong("groupId") ?: return@composable
            val expenseId = entry.arguments?.getLong("expenseId") ?: Routes.NEW
            ExpenseEditScreen(
                groupId = groupId,
                expenseId = expenseId,
                onDone = { navController.popBackStack() },
            )
        }
    }
}
