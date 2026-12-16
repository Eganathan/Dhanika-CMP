package dev.eknath.dhanika

import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.eknath.dhanika.ui.ADD_EXPENSE
import dev.eknath.dhanika.ui.openAction
import java.awt.Dimension

fun main() {
    initKoin()
    val logo = BitmapPainter(Thread.currentThread().contextClassLoader.getResourceAsStream("logo.png")!!.use { it.readAllBytes().decodeToImageBitmap() })
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Dhanika",
            icon = logo,
            state = rememberWindowState(width = 1180.dp, height = 800.dp),
            onPreviewKeyEvent = {
                // Ctrl+N, or Cmd+N on a Mac
                val add = it.type == KeyEventType.KeyDown && it.key == Key.N && (it.isCtrlPressed || it.isMetaPressed)
                if (add) openAction(ADD_EXPENSE)
                add
            },
        ) {
            window.minimumSize = Dimension(360, 480)
            App()
        }
    }
}
