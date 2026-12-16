package dev.eknath.dhanika.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.eknath.components.readable

/** What money is spent on, or comes from. */
object CategoryIcons {
    val Home = Icons.Filled.Home
    val Groceries = Icons.Filled.ShoppingCart
    val Health = Icons.Filled.Favorite
    val Phone = Icons.Filled.Phone
    val Star = Icons.Filled.Star
    val Food = icon("Food", "M11,9 H9 V2 H7 V9 H5 V2 H3 V9 C3,11.1 4.7,12.8 6.8,13 V22 H9.2 V13 C11.3,12.8 13,11.1 13,9 V2 H11 Z M16,6 V14 H18.5 V22 H21 V2 C18.2,2 16,4.2 16,6 Z")
    val Car = icon("Car", "M18.9,6 C18.7,5.4 18.2,5 17.5,5 H6.5 C5.8,5 5.3,5.4 5.1,6 L3,12 V20 A1,1 0 0,0 4,21 H5 A1,1 0 0,0 6,20 V19 H18 V20 A1,1 0 0,0 19,21 H20 A1,1 0 0,0 21,20 V12 Z M6.5,13 A1.5,1.5 0 1,0 6.5,16 A1.5,1.5 0 1,0 6.5,13 Z M17.5,13 A1.5,1.5 0 1,0 17.5,16 A1.5,1.5 0 1,0 17.5,13 Z M5,11 L6.5,6.5 H17.5 L19,11 Z")
    val Travel = icon("Travel", "M21,16 V14 L13,9 V3.5 A1.5,1.5 0 0,0 10,3.5 V9 L2,14 V16 L10,13.5 V19 L8,20.5 V22 L11.5,21 L15,22 V20.5 L13,19 V13.5 Z")
    val Bills = icon("Bills", "M5,2 L7,3.5 L9.5,2 L12,3.5 L14.5,2 L17,3.5 L19,2 V22 L17,20.5 L14.5,22 L12,20.5 L9.5,22 L7,20.5 L5,22 Z M8,7 V9 H16 V7 Z M8,11 V13 H16 V11 Z M8,15 V17 H13 V15 Z")
    val Power = icon("Power", "M13,2 L5,14 H11 L10,22 L19,10 H13 Z")
    val Shopping = icon("Shopping", "M8,7 V6 A4,4 0 0,1 16,6 V7 H18 L19.5,21 H4.5 L6,7 Z M10,7 H14 V6 A2,2 0 0,0 10,6 Z")
    val Fun = icon("Fun", "M3,5 H21 V10 A2,2 0 0,0 21,14 V19 H3 V14 A2,2 0 0,0 3,10 Z M13,7 V10 H15 V7 Z M13,14 V17 H15 V14 Z")
    val Fitness = icon("Fitness", "M1,9 H3.5 V15 H1 Z M4.5,6 H8 V11 H16 V6 H19.5 V18 H16 V13 H8 V18 H4.5 Z M20.5,9 H23 V15 H20.5 Z")
    val Learning = icon("Learning", "M12,3 L1,9 L12,15 L21,10.1 V17 H23 V9 Z M5,13.2 V17.2 L12,21 L19,17.2 V13.2 L12,17 Z")
    val Gift = icon("Gift", "M3,8 H11 V12 H3 Z M13,8 H21 V12 H13 Z M4,13 H11 V21 H4 Z M13,13 H20 V21 H13 Z M11.5,7 C7.5,7.5 5,5.5 6.8,3.3 C8.6,1.5 11,3.8 11.5,7 Z M12.5,7 C13,3.8 15.4,1.5 17.2,3.3 C19,5.5 16.5,7.5 12.5,7 Z")
    val Pets = icon("Pets", "M4.5,7 A2.5,2.5 0 1,0 4.5,12 A2.5,2.5 0 1,0 4.5,7 Z M9,3 A2.5,2.5 0 1,0 9,8 A2.5,2.5 0 1,0 9,3 Z M15,3 A2.5,2.5 0 1,0 15,8 A2.5,2.5 0 1,0 15,3 Z M19.5,7 A2.5,2.5 0 1,0 19.5,12 A2.5,2.5 0 1,0 19.5,7 Z M12,10.5 C9,10.5 8,14 6,16 C4,18 5,21.5 8,21.5 C9.5,21.5 10.5,21 12,21 C13.5,21 14.5,21.5 16,21.5 C19,21.5 20,18 18,16 C16,14 15,10.5 12,10.5 Z")
    val Pay = icon("Pay", "M2,6 H22 V18 H2 Z M12,9 A3,3 0 1,0 12,15 A3,3 0 1,0 12,9 Z M4,8 V10 H6 V8 Z M18,14 V16 H20 V14 Z")
    val Tag = icon("Tag", "M3,3 H12 L21,12 L12,21 L3,12 Z M7,5.5 A1.5,1.5 0 1,0 7,8.5 A1.5,1.5 0 1,0 7,5.5 Z")
}

/** An [icon] on a disc of [color]. */
@Composable
fun IconDisc(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(modifier.size(size).background(color, CircleShape), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(size / 2), tint = color.readable()) }
}
