## What changed

- Amounts are read and shown with your region's marks, so "12,50" is never taken as 1,250. Amount fields group the number while you type.
- A short form that you changed asks before a stray press, drag or Back throws it away.
- CSV import reads semicolons and decimal commas, and asks when an amount could be read two ways.
- Search at the top finds screens and settings. A new landing screen and two steps of setting up.
- Ten languages, and more currencies.
- The web app says when a new version is out, and asks the browser to keep your data.
- The sheet screen says what a sheet gets, and has a **Paste** button for the connection code.
- The privacy, terms and support pages say what a sheet does not hold.
- Android and the web look for switches, questions, sheets and calendars as before. iPhone and iPad use the system's own.

## Install Dhanika

| Device | File | Notes |
|---|---|---|
| Any, in a browser | [dhanika.eknath.dev](https://dhanika.eknath.dev/) | Choose **Install** in Chrome or Edge, or **Add to Home Screen** on a phone. Updates itself. |
| Android | `Dhanika-android.apk` | Open it on the phone and allow installing from this source. |
| Mac | `Dhanika-mac.dmg` | Not signed by Apple yet. After the first try, choose **Open Anyway** in **System Settings > Privacy & Security**. |
| Windows | `Dhanika-windows.msi` | Not signed yet. Choose **More info > Run anyway**. |
| Linux | `Dhanika-linux.deb` | `sudo apt install ./Dhanika-linux.deb` |
| iPhone | `Dhanika-iphone-unsigned.ipa` | Needs iOS or iPadOS 18.2 or later. Not signed: sign it yourself with AltStore or Sideloadly. With a free Apple ID that copy lasts 7 days. The Home Screen widget needs a paid account. |

`Dhanika-google-play.aab` is the file for Google Play, not for installing. `SHA256SUMS.txt` lets you check that a file is the one built here.

Your data stays on your device. To share your transactions, accounts and categories between devices, connect them to a Google Sheet of your own: see `sheet/README.md`. Budgets, repeating payments and settings are not shared this way.
