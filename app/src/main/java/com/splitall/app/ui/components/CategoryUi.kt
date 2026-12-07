package com.splitall.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.splitall.app.R
import com.splitall.app.data.model.ExpenseCategory

fun ExpenseCategory.icon(): ImageVector = when (this) {
    ExpenseCategory.FOOD -> Icons.Outlined.Restaurant
    ExpenseCategory.DRINKS -> Icons.Outlined.LocalBar
    ExpenseCategory.TRANSPORT -> Icons.Outlined.DirectionsBus
    ExpenseCategory.ACCOMMODATION -> Icons.Outlined.Hotel
    ExpenseCategory.ACTIVITIES -> Icons.Outlined.Celebration
    ExpenseCategory.SHOPPING -> Icons.Outlined.ShoppingBag
    ExpenseCategory.UTILITIES -> Icons.Outlined.Bolt
    ExpenseCategory.GIFTS -> Icons.Outlined.CardGiftcard
    ExpenseCategory.OTHER -> Icons.Outlined.MoreHoriz
}

@Composable
fun ExpenseCategory.label(): String = stringResource(
    when (this) {
        ExpenseCategory.FOOD -> R.string.category_food
        ExpenseCategory.DRINKS -> R.string.category_drinks
        ExpenseCategory.TRANSPORT -> R.string.category_transport
        ExpenseCategory.ACCOMMODATION -> R.string.category_accommodation
        ExpenseCategory.ACTIVITIES -> R.string.category_activities
        ExpenseCategory.SHOPPING -> R.string.category_shopping
        ExpenseCategory.UTILITIES -> R.string.category_utilities
        ExpenseCategory.GIFTS -> R.string.category_gifts
        ExpenseCategory.OTHER -> R.string.category_other
    }
)
