package dev.eknath.shortcuts

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/**
 * Opens [activity] with the shortcut's id as the intent action.
 *
 * @param icon the drawable for an icon name.
 */
public class AndroidShortcuts(
    private val context: Context,
    private val activity: Class<out Activity>,
    private val icon: (name: String) -> Int,
) : Shortcuts() {
    override fun show(shortcuts: List<Shortcut>) {
        val shown = shortcuts.take(ShortcutManagerCompat.getMaxShortcutCountPerActivity(context))
        ShortcutManagerCompat.setDynamicShortcuts(context, shown.mapIndexed { rank, shortcut ->
            ShortcutInfoCompat.Builder(context, shortcut.id)
                .setShortLabel(shortcut.label)
                .setLongLabel(shortcut.longLabel)
                .setIcon(IconCompat.createWithResource(context, icon(shortcut.icon)))
                .setIntent(Intent(context, activity).setAction(shortcut.id))
                .setRank(rank)
                .build()
        })
    }
}
