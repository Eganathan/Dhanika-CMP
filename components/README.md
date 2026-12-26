# components

Compose Multiplatform parts with a look of their own, for any app: Android, iOS, desktop and web.

## Set up

Put the app inside `KitTheme(KitStyle(…))`, with your colours and text styles. Nothing else is needed, on iOS either: the framework of an app needs no `export` for what this module uses inside.

The alert of iOS follows the window's light or dark style, not `KitStyle`. An app with its own light and dark switch should set `overrideUserInterfaceStyle` on its windows, as `shared/src/iosMain/.../SystemBars.ios.kt` does.

## What is in it

| Kind | Parts |
| --- | --- |
| Press and choose | `PressButton`, `InkChip`, `SwitchRow`, `InkSwitch`, `SlidePicker`, `Wheel`, `Calendar` |
| Type | `InkField`, `PickField`, `AmountField`, `AmountPad` |
| Above the page | `Sheet` with `SheetFor` and `SheetWhile`, `ConfirmAlert` |
| Lay out | `AppShell`, `Dock`, `SideDock`, `PaneLayout`, `PaneFrame`, `SearchFrame`, `Card`, `ListRow`, `SectionTitle`, `PinnedHeader`, `Fold`, `CardStack`, `ReorderColumn`, `SwipeAway` |
| Show | `Ring`, `Meter`, `Bars`, `PairBars`, `SplitBar`, `RollingNumber`, `Steps`, `InkScene`, `InkReveal` |

## Drawn by the system on iPhone and iPad

Elsewhere these two have our own look.

`SwitchRow` is a setting with its words. On iOS its switch is a `UISwitch`. It is our own few lines: the switch of Calf 1.0.0 only looks like one. It lies above what Compose draws, so nothing drawn by Compose can cover it.

```kotlin
SwitchRow("Reminders", on, { on = it }, note = "Every evening")
```

`ConfirmAlert` asks before something that cannot be undone. On iOS it is the system's alert, shown by [Calf](https://github.com/MohamedRejeb/Calf), which brings Material along there. Its red is Apple's.

```kotlin
ConfirmAlert(asks, "Delete it?", "It cannot be brought back.", "Delete", "Keep", onConfirm = { asks = false; delete() }, onClose = { asks = false })
```

Every part can be tried in `designsystem`'s `Gallery`: on the web at `#components`, and in a debug build on an iOS simulator with the `--components` launch argument.
