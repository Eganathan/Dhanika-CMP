package dev.eknath.dhanika.designsystem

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

object AppIcons {
    val Home = Icons.Filled.Home
    val List = Icons.AutoMirrored.Filled.List
    val Add = Icons.Filled.Add
    val Back = Icons.AutoMirrored.Filled.ArrowBack
    val Previous = Icons.AutoMirrored.Filled.KeyboardArrowLeft
    val Next = Icons.AutoMirrored.Filled.KeyboardArrowRight
    val Down = Icons.Filled.KeyboardArrowDown
    val Check = Icons.Filled.Check
    val Close = Icons.Filled.Close
    val Delete = Icons.Filled.Delete
    val Date = Icons.Filled.DateRange
    val Search = Icons.Filled.Search
    val Settings = Icons.Filled.Settings

    val Backspace = icon("Backspace", "M22,3 H7 C6.3,3 5.8,3.3 5.4,3.9 L0,12 L5.4,20.1 C5.8,20.6 6.3,21 7,21 H22 A2,2 0 0,0 24,19 V5 A2,2 0 0,0 22,3 Z M19,15.6 L17.6,17 L14,13.4 L10.4,17 L9,15.6 L12.6,12 L9,8.4 L10.4,7 L14,10.6 L17.6,7 L19,8.4 L15.4,12 Z")

    /** A circle with a slice pulled out. */
    val Budget = icon("Budget", "M11,3.1 A9,9 0 1,0 20.9,13 L11,13 Z M13,2 L13,11 L22,11 A9,9 0 0,0 13,2 Z")

    /** A wallet with a clasp. */
    val Accounts = icon("Accounts", "M4,5 H18 A2,2 0 0,1 20,7 V8 H13 A2,2 0 0,0 11,10 V14 A2,2 0 0,0 13,16 H20 V17 A2,2 0 0,1 18,19 H4 A2,2 0 0,1 2,17 V7 A2,2 0 0,1 4,5 Z M13,10 H22 V14 H13 Z")

    private fun icon(name: String, path: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(path), fill = SolidColor(Color.Black)).build()
}
