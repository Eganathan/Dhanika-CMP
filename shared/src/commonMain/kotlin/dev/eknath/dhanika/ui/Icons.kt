package dev.eknath.dhanika.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.vector.ImageVector
import dev.eknath.dhanika.data.CategoryIcon
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.designsystem.AppIcons
import dev.eknath.dhanika.designsystem.CategoryIcons

val EntryKind.icon: ImageVector get() = when (this) {
    EntryKind.Expense -> AppIcons.Expense
    EntryKind.Income -> AppIcons.Income
    EntryKind.Transfer -> AppIcons.Transfer
}

/** Red for money going out and green for money coming in, everywhere. A transfer is neither, so it has none. */
val EntryKind.color: Color? @Composable get() = when (this) {
    EntryKind.Expense -> MaterialTheme.colorScheme.error
    EntryKind.Income -> MaterialTheme.colorScheme.tertiary
    EntryKind.Transfer -> null
}

/** For the arrows in a picker. */
@Composable
fun kindTints(): Map<EntryKind, Color> = buildMap { EntryKind.entries.forEach { kind -> kind.color?.let { put(kind, it) } } }

/** The one of a category, or the arrows of a transfer, which has no category. */
fun iconOf(kind: EntryKind, category: CategoryIcon?): ImageVector = if (kind == EntryKind.Transfer) kind.icon else category.vector

/** A category without one gets the tag. */
val CategoryIcon?.vector: ImageVector get() = when (this) {
    CategoryIcon.Food -> CategoryIcons.Food
    CategoryIcon.Groceries -> CategoryIcons.Groceries
    CategoryIcon.Home -> CategoryIcons.Home
    CategoryIcon.Car -> CategoryIcons.Car
    CategoryIcon.Travel -> CategoryIcons.Travel
    CategoryIcon.Bills -> CategoryIcons.Bills
    CategoryIcon.Power -> CategoryIcons.Power
    CategoryIcon.Shopping -> CategoryIcons.Shopping
    CategoryIcon.Phone -> CategoryIcons.Phone
    CategoryIcon.Health -> CategoryIcons.Health
    CategoryIcon.Fitness -> CategoryIcons.Fitness
    CategoryIcon.Fun -> CategoryIcons.Fun
    CategoryIcon.Learning -> CategoryIcons.Learning
    CategoryIcon.Gift -> CategoryIcons.Gift
    CategoryIcon.Pets -> CategoryIcons.Pets
    CategoryIcon.Pay -> CategoryIcons.Pay
    CategoryIcon.Star -> CategoryIcons.Star
    CategoryIcon.Tag, null -> CategoryIcons.Tag
}
