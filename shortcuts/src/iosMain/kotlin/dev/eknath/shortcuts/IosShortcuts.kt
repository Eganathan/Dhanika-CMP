package dev.eknath.shortcuts

import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationShortcutIcon
import platform.UIKit.UIApplicationShortcutItem
import platform.UIKit.shortcutItems

/**
 * iOS hands a used shortcut to the app's scene delegate, with the shortcut's id as its type.
 * Publish from the main thread.
 *
 * @param symbol the SF Symbol for an icon name.
 */
public class IosShortcuts(private val symbol: (name: String) -> String) : Shortcuts() {
    override fun show(shortcuts: List<Shortcut>) {
        UIApplication.sharedApplication.shortcutItems = shortcuts.map {
            UIApplicationShortcutItem(
                type = it.id,
                localizedTitle = it.label,
                localizedSubtitle = null,
                icon = UIApplicationShortcutIcon.iconWithSystemImageName(symbol(it.icon)),
                userInfo = null,
            )
        }
    }
}
