<img src="logo.svg" width="96" alt="Dhanika logo">

# Dhanika

Dhanika shows what is left to spend this month. Add an expense in a few seconds, set a limit for the month or for a category, and see where the money went. Everything stays on your device.

It runs on Android, iOS, desktop and the web from one Kotlin Multiplatform codebase, on phones, tablets and large windows. It is also how I learn this technology, so issues and feedback are very welcome.

## Get it

- Android: [Google Play](https://play.google.com/store/apps/details?id=dev.eknath.dhanika) — closed testing is open, [join the test](https://play.google.com/apps/testing/dev.eknath.dhanika) and your feedback shapes the next build.
- Web: [dhanika.eknath.dev](https://dhanika.eknath.dev), data stays in that browser.

## Modules

| Module | What it holds |
| --- | --- |
| `androidApp`, `desktopApp`, `iosApp`, `webApp` | Small entry points, and the Home Screen widgets of Android and iOS |
| `shared` | Data (Room), screens, navigation and the parts the widget is made of |
| `components` | Buttons, fields, a calendar, a stack of cards, a number pad and more with a look of their own, for any app. It knows nothing about Dhanika or Material |
| `state` | What a screen reads (`ContentState`) and what a form knows (`FormState`), in plain Kotlin |
| `state-compose` | Joins those forms to Compose and ViewModels, without a look of its own |
| `sqlite-web-worker` | The SQLite worker Room needs in a browser |
| `designsystem` | Colours, type, shared components, and the frame that becomes a bottom bar, a rail or a sidebar |
| `widgetkit` | A small library for Home Screen widgets described in shared Kotlin. It knows nothing about Dhanika |
| `widgetkit-editor` | The screen where people drag those parts into their own widget. It knows nothing about Dhanika either |
| `shortcuts` | The actions shown when someone holds the app icon, on Android and iOS |
| `files` | Saves a text file where the person chooses, and opens one, on all platforms |
| `reminders` | Notifications on a day, planned on the device, for Android and iOS |
| `applock` | Asks the device whose it is, with a face, a fingerprint or the code, for Android and iOS |

`components`, `state`, `state-compose`, `sqlite-web-worker`, `widgetkit`, `widgetkit-editor`, `shortcuts`, `files`, `reminders` and `applock` never depend on Dhanika, so another app can take any of them.

`widgetkit` and `widgetkit-editor` stay two modules, because the widget itself runs without Compose UI and an app can draw its widgets without offering an editor. `shared` stays one: its screens all use the same data and change together, and what another app can use is already outside it.

Every component can be seen and tried at [dhanika.eknath.dev/#components](https://dhanika.eknath.dev/#components).

What someone sees first is in `shared/.../ui/welcome`: the landing screen (`Landing.kt`), then two steps of setting up. The landing screen never scrolls, so a new line on it needs its height counted in `landingParts` (the word under the example ring isn't counted: the ring gets smaller instead). What tests can't show is in `docs/try-by-hand.md`.

## Your data

Settings can save everything as one backup file and bring it back, or export and import transactions as a CSV table. An imported table may have `;` between its columns and a decimal comma. One mark is chosen for the whole file, and the person is asked when it could be either (`data/Table.kt`). A new version of the app upgrades the data it finds. If it ever can't, it says so and deletes nothing. A new table or column needs a row or a value in `money()` in `DatabaseTest.kt`, which checks the upgrade from every version. The web app asks the browser to keep its storage, and the backup screen says so when the browser didn't agree.

A connected Google Sheet gets only transactions, categories and accounts (`data/SyncMark.kt`). Budgets, repeating payments and settings stay on the device. The sheet screen, Help, the pages in `webApp/src/wasmJsMain/resources`, `sheet/README.md` and `RELEASES.md` say so: change them together with what is sent.

## Forms

Every form that saves something is a small class that follows one interface, `FormState`: change a field, leave it, submit. The class says what its fields are, what makes them right and what it produces. When a message shows, what happens on a double press and what a failed save keeps is the same everywhere. See `CategoryForm.kt` for a short example.

A short form in a sheet is a `FormSheet`, which asks before a stray press, drag or Back loses a change. A UI test sends Back with `DirectNavigationEventInput` (`FormSheetUiTest.kt`); a test window passes no Escape on.

An amount is typed into `AmountOf` (`ui/Forms.kt`), never `TextOf`. It groups the number while it is typed, and the form holds the plain number (`1250.50`), so fill it with `editableMoney`.

Colours live in `designsystem/Palette.kt`, used by both the app and the widget. Text lives in `shared/src/commonMain/composeResources/values/strings.xml`. Write an apostrophe as it is: `\'` shows the backslash on screen.

## Run it

You need JDK 17 or newer.

```sh
./gradlew :desktopApp:run            # desktop
./gradlew :androidApp:installDebug   # a connected Android device or emulator
./gradlew :androidApp:installFast    # the same without debugging, to judge how smooth it is
./gradlew :webApp:wasmJsBrowserDevelopmentRun   # a browser
./gradlew desktopTest                # tests
node --test webApp/tests/sw.test.mjs # tests of the service worker that keeps the web app offline
```

For iOS, open `iosApp/iosApp.xcodeproj` in Xcode and run it. On a real iPhone, put your team id in `iosApp/Configuration/Config.xcconfig`; the app and its widget share an App Group, which Xcode registers for that team.

The desktop app keeps its data in `~/.dhanika`. To try it with separate data, set the system property `dhanika.data` to another folder.

The web version is published to [dhanika.eknath.dev](https://dhanika.eknath.dev) from `master`. The data stays in that browser, and only one tab can have the app open at a time.

The version of all platforms is in `version.properties`. Settings shows it with the commit it was built from.

## Release it

A tag builds every app and puts them on one [GitHub release](https://github.com/Eganathan/Dhanika-CMP/releases), with the notes in `RELEASES.md`: an Android APK and the bundle for Google Play, an unsigned iPhone IPA, and installers for Mac, Windows and Linux. The web version is published from `master` as before, and can be installed from the browser.

1. Raise `MARKETING_VERSION`, and `CURRENT_PROJECT_VERSION` by one, in `version.properties`. Google Play refuses a number it has had.
2. `git tag v1.2.0 && git push origin v1.2.0`, with the same version.

**Run workflow** on the Release workflow builds everything without releasing it. The Android files need the key in the repository's secrets; `.github/workflows/release.yml` says how.

## Licence

Copyright 2025-2026 Eganathan R. All rights reserved.

You are welcome to read the code and to use the app. Please ask first, in an [issue](https://github.com/Eganathan/Dhanika-CMP/issues), before you copy, change or publish any of it. The libraries and the typeface it uses keep their own licences.

## Credits

The typeface is [Manrope](https://github.com/googlefonts/manrope), under the SIL Open Font License (`designsystem/Manrope-OFL.txt`).
