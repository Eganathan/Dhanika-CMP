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

[Calf](https://github.com/MohamedRejeb/Calf) draws these two on iOS, and brings Material along there. Elsewhere they have our own look.

`SwitchRow` is a setting with its words. On iOS it is a switch in the shape of the system's, which Calf draws itself (it is not a `UISwitch`).

```kotlin
SwitchRow("Reminders", on, { on = it }, note = "Every evening")
```

`ConfirmAlert` asks before something that cannot be undone. On iOS it is the system's alert, whose red is Apple's.

```kotlin
ConfirmAlert(asks, "Delete it?", "It cannot be brought back.", "Delete", "Keep", onConfirm = { asks = false; delete() }, onClose = { asks = false })
```

Every part can be tried in `designsystem`'s `Gallery`: on the web at `#components`, and in a debug build on an iOS simulator with the `--components` launch argument.
