package dev.eknath.dhanika.designsystem

import androidx.compose.ui.graphics.PathFillType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import dev.eknath.components.ShellPlatform
import dev.eknath.components.shellPlatform

object AppIcons {
    val Home = Icons.Filled.Home
    val List = Icons.AutoMirrored.Filled.List
    val Add = Icons.Filled.Add
    /** Apple points back with a chevron, the others with an arrow. Both turn round in a right-to-left language. */
    val Back = if (shellPlatform == ShellPlatform.Apple) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.ArrowBack
    val Previous = Icons.AutoMirrored.Filled.KeyboardArrowLeft
    val Next = Icons.AutoMirrored.Filled.KeyboardArrowRight
    val Down = Icons.Filled.KeyboardArrowDown
    val Check = Icons.Filled.Check
    val Close = Icons.Filled.Close
    val Delete = Icons.Filled.Delete
    val Date = Icons.Filled.DateRange
    val Search = Icons.Filled.Search
    val Menu = icon("Menu", "M3,6 H21 V8 H3 Z M3,11 H21 V13 H3 Z M3,16 H21 V18 H3 Z")
    val Settings = Icons.Filled.Settings

    val Backspace = icon("Backspace", "M22,3 H7 C6.3,3 5.8,3.3 5.4,3.9 L0,12 L5.4,20.1 C5.8,20.6 6.3,21 7,21 H22 A2,2 0 0,0 24,19 V5 A2,2 0 0,0 22,3 Z M19,15.6 L17.6,17 L14,13.4 L10.4,17 L9,15.6 L12.6,12 L9,8.4 L10.4,7 L14,10.6 L17.6,7 L19,8.4 L15.4,12 Z")

    /** A circle with a slice pulled out. */
    val Budget = icon("Budget", "M11,3.1 A9,9 0 1,0 20.9,13 L11,13 Z M13,2 L13,11 L22,11 A9,9 0 0,0 13,2 Z")

    /** A wallet with a clasp. */
    val Accounts = icon("Accounts", "M4,5 H18 A2,2 0 0,1 20,7 V8 H13 A2,2 0 0,0 11,10 V14 A2,2 0 0,0 13,16 H20 V17 A2,2 0 0,1 18,19 H4 A2,2 0 0,1 2,17 V7 A2,2 0 0,1 4,5 Z M13,10 H22 V14 H13 Z")
    val Chart = icon("Chart", "M4,11 H8 V20 H4 Z M10,4 H14 V20 H10 Z M16,8 H20 V20 H16 Z")

    /** Two arrows that go round. */
    val Sync = icon("Sync", "M12,4 V1 L8,5 L12,9 V6 A6,6 0 0,1 17.2,15 L18.7,16.5 A8,8 0 0,0 12,4 Z M12,18 A6,6 0 0,1 6.8,9 L5.3,7.5 A8,8 0 0,0 12,20 V23 L16,19 L12,15 Z")

    val Clock = icon("Clock", "M12,2 A10,10 0 1,0 12,22 A10,10 0 1,0 12,2 Z M12,4 A8,8 0 1,1 12,20 A8,8 0 1,1 12,4 Z M11,7 H13 V11.6 L16.2,14.8 L14.8,16.2 L11,12.4 Z")

    /** What a row is dragged by, and a closed lock. */
    val Grip = icon("Grip", "M4,9 H20 V11 H4 Z M4,13 H20 V15 H4 Z")
    val Lock = icon("Lock", "M7,10 V7 A5,5 0 0,1 17,7 V10 H18 A2,2 0 0,1 20,12 V20 A2,2 0 0,1 18,22 H6 A2,2 0 0,1 4,20 V12 A2,2 0 0,1 6,10 Z M9,10 H15 V7 A3,3 0 0,0 9,7 Z M11,14 H13 V18 H11 Z")

    /** Money going out, coming in, and moving between one's own accounts. */
    val Expense = icon("Expense", "M6,16.6 L14.6,8 H8 V6 H18 V16 H16 V9.4 L7.4,18 Z")
    val Income = icon("Income", "M18,7.4 L9.4,16 H16 V18 H6 V8 H8 V14.6 L16.6,6 Z")
    val Transfer = icon("Transfer", "M7,11 L3,15 L7,19 V16 H14 V14 H7 Z M21,9 L17,5 V8 H10 V10 H17 V13 Z")
}

/** A shape inside another one is a hole. */
internal fun icon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(path), PathFillType.EvenOdd, fill = SolidColor(Color.Black)).build()
