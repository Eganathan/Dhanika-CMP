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

    /** A circle with a slice pulled out. */
    val Budget = icon("Budget", "M11,3.1 A9,9 0 1,0 20.9,13 L11,13 Z M13,2 L13,11 L22,11 A9,9 0 0,0 13,2 Z")

    /** A wallet with a clasp. */
    val Accounts = icon("Accounts", "M4,5 H18 A2,2 0 0,1 20,7 V8 H13 A2,2 0 0,0 11,10 V14 A2,2 0 0,0 13,16 H20 V17 A2,2 0 0,1 18,19 H4 A2,2 0 0,1 2,17 V7 A2,2 0 0,1 4,5 Z M13,10 H22 V14 H13 Z")

    private fun icon(name: String, path: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(path), fill = SolidColor(Color.Black)).build()
}
