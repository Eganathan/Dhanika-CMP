# components

Compose Multiplatform parts with a look of their own, for any app: Android, iOS, desktop and web.

## Set up

Put the app inside `KitTheme(KitStyle(…))`, with your colours and text styles. The framework of an iOS app needs no `export` for what this module uses inside.

On iOS the app's `Info.plist` needs one line, which a Compose app usually has already: a sheet is a Compose view controller of its own, and Compose stops the app without it.

```xml
<key>CADisableMinimumFrameDurationOnPhone</key><true/>
```

The alert and the switch of iOS follow the window's light or dark style, not `KitStyle`. An app with its own light and dark switch should set `overrideUserInterfaceStyle` on its windows, as `shared/src/iosMain/.../SystemBars.ios.kt` does. The calendar and the choice menu follow `KitStyle` by themselves.

## What is in it

| Kind | Parts |
| --- | --- |
| Press and choose | `PressButton`, `InkChip`, `ChoiceMenu`, `SwitchRow`, `InkSwitch`, `SlidePicker`, `Wheel`, `Calendar` |
| Type | `InkField`, `PickField`, `AmountField`, `AmountPad` |
| Above the page | `Sheet` with `SheetFor` and `SheetWhile`, `ConfirmAlert` |
| Lay out | `AppShell`, `Dock`, `SideDock`, `PaneLayout`, `PaneFrame`, `SearchFrame`, `Card`, `ListRow`, `SectionTitle`, `PinnedHeader`, `Fold`, `CardStack`, `ReorderColumn`, `SwipeAway` |
| Show | `Ring`, `Meter`, `Bars`, `PairBars`, `SplitBar`, `RollingNumber`, `Steps`, `InkScene`, `InkReveal` |

## Drawn by the system on iPhone and iPad

Elsewhere these five have our own look.

`Sheet`, with `SheetFor` and `SheetWhile`, is something to choose or fill in above the page. On iOS it is the system's sheet, shown by Calf, at full height. `actions` stay in view under what scrolls, and `mayClose` is asked before a drag or a press outside closes it. While the app isn't the active one the sheet shows nothing: it lies above anything the app draws to hide itself in the list of open apps.

```kotlin
SheetWhile(open) { Sheet({ open = false }) { BasicText("Hello") } }
```

`Calendar` picks a `LocalDate`. On iOS it is a `UICalendarView`, in the device's language, so its `CalendarWords` are not used there. A day goes there and back as year, month and day of the month, so no time zone can move it.

```kotlin
Calendar(day, today, words, onPick = { day = it })
```

`ChoiceMenu` picks one out of a few. On iOS it is a button that opens the system's menu, with a mark at the chosen one; elsewhere it is a chip for each. The menu is UIKit's own: an item of Calf 1.0.0 can't be marked as chosen.

```kotlin
ChoiceMenu(listOf(1 to "Cash", 2 to "Bank"), account, { account = it }, title = "Account")
```

`SwitchRow` is a setting with its words. On iOS its switch is a `UISwitch`. It is our own few lines: the switch of Calf 1.0.0 only looks like one. It lies above what Compose draws, so nothing drawn by Compose can cover it.

```kotlin
SwitchRow("Reminders", on, { on = it }, note = "Every evening")
```

`ConfirmAlert` asks before something that cannot be undone. On iOS it is the system's alert, shown by [Calf](https://github.com/MohamedRejeb/Calf), which brings Material along there. Its red is Apple's.

```kotlin
ConfirmAlert(asks, "Delete it?", "It cannot be brought back.", "Delete", "Keep", onConfirm = { asks = false; delete() }, onClose = { asks = false })
```

Every part can be tried in `designsystem`'s `Gallery`: on the web at `#components`, and in a debug build on an iOS simulator with the `--components` launch argument.
