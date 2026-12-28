package com.rupayflow.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector
import com.rupayflow.app.data.local.CategoryEntity
import com.rupayflow.app.data.local.TransactionEntity
import com.rupayflow.app.domain.model.TransactionType

/**
 * Maps categories and transaction states to consistent rounded Material vector icons,
 * replacing generic emoji stand-ins for cleaner visual craft.
 */
object CategoryIcons {

    fun forCategory(category: CategoryEntity?): ImageVector {
        val name = category?.name?.lowercase().orEmpty()
        return when {
            name.contains("food") || name.contains("dining") || name.contains("coffee") -> Icons.Rounded.Restaurant
            name.contains("grocer") -> Icons.Rounded.LocalGroceryStore
            name.contains("transport") || name.contains("travel") || name.contains("fuel") || name.contains("cab") -> Icons.Rounded.DirectionsCar
            name.contains("shop") -> Icons.Rounded.ShoppingBag
            name.contains("bill") || name.contains("util") || name.contains("electric") -> Icons.Rounded.Bolt
            name.contains("subscri") -> Icons.Rounded.Autorenew
            name.contains("entertain") || name.contains("movie") -> Icons.Rounded.Movie
            name.contains("health") || name.contains("med") -> Icons.Rounded.Favorite
            name.contains("rent") || name.contains("house") || name.contains("home") -> Icons.Rounded.Home
            name.contains("transfer") -> Icons.Rounded.SwapHoriz
            name.contains("salary") || name.contains("income") -> Icons.Rounded.WorkOutline
            name.contains("freelance") || name.contains("work") -> Icons.Rounded.LaptopMac
            name.contains("refund") -> Icons.Rounded.Replay
            name.contains("bank") || name.contains("save") || name.contains("invest") -> Icons.Rounded.AccountBalance
            category == null -> Icons.Rounded.HelpOutline
            else -> Icons.Rounded.Category
        }
    }

    fun forTransaction(txn: TransactionEntity, category: CategoryEntity?): ImageVector {
        return when {
            txn.isIgnored -> Icons.Rounded.VisibilityOff
            txn.type == TransactionType.SELF_TRANSFER -> Icons.Rounded.SwapHoriz
            else -> forCategory(category)
        }
    }
}
