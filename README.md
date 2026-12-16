<img src="logo.svg" width="96" alt="Dhanika logo">

# Dhanika

Dhanika shows what is left to spend this month. Add an expense in a few seconds, set a limit for the month or for a category, and see where the money went. Everything stays on your device.

It runs on Android, iOS and desktop from one Kotlin Multiplatform codebase, on phones, tablets and large windows. It is also how I learn this technology, so issues and feedback are very welcome.

## Modules

| Module | What it holds |
| --- | --- |
| `androidApp`, `desktopApp`, `iosApp` | Small entry points, and the Android Home Screen widget |
| `shared` | Data (Room), screens, navigation and the parts the widget is made of |
| `components` | Buttons, chips, a number pad and more with a look of their own, for any app. It knows nothing about Dhanika or Material |
| `designsystem` | Colours, type, shared components, and the frame that becomes a bottom bar, a rail or a sidebar |
| `widgetkit` | A small library for Home Screen widgets described in shared Kotlin. It knows nothing about Dhanika |
| `widgetkit-editor` | The screen where people drag those parts into their own widget. It knows nothing about Dhanika either |
| `shortcuts` | The actions shown when someone holds the app icon, on Android and iOS |

Colours live in `designsystem/Palette.kt`, used by both the app and the widget. Text lives in `shared/src/commonMain/composeResources/values/strings.xml`.

## Run it

You need JDK 17 or newer.

```sh
./gradlew :desktopApp:run            # desktop
./gradlew :androidApp:installDebug   # a connected Android device or emulator
./gradlew :androidApp:installFast    # the same without debugging, to judge how smooth it is
./gradlew :shared:desktopTest        # tests
```

For iOS, open `iosApp/iosApp.xcodeproj` in Xcode and run it.

The desktop app keeps its data in `~/.dhanika`. To try it with separate data, set the system property `dhanika.data` to another folder.

## Credits

The typeface is [Manrope](https://github.com/googlefonts/manrope), under the SIL Open Font License (`designsystem/Manrope-OFL.txt`).
