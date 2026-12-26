# Try by hand

## Before and after publishing, on your iPhone

1. Before: in the Home Screen app, **Settings → Backup and import → Save a backup**. Check that the file is in Files.
2. Before: add a transaction you will recognise, and note what Home says. With a sheet connected, press **Sync** too.
3. Publish from the computer, never with force: `git switch master && git pull && git merge dev_eknath && git push`
4. After: close the app and open it with a connection, twice if need be. **Settings** ends with a new commit, and step 2 is all there.
5. Add, edit and delete a transaction. Close and open again: it is as you left it.
6. Set a monthly limit: the number keyboard opens, **Save** can be reached, and Safari's **Done** closes the keyboard.
7. **Settings → Your Google Sheet**, not yet connected: copy your code, press **Paste**, tap iPhone's own **Paste** if it shows one.
8. Connected: **Sync now** says all is in step, and the sheet has what you added.
9. In aeroplane mode, close and open the app: it opens with your data.
10. If data is missing or wrong, stop entering, and restore the backup from step 1.

## Everything else

What tests can't show, to try on a real screen. There are three lists: on a [phone](#phone), in the [web app](#web-app) and in the [iPhone simulator](#iphone-simulator).

## Phone

A real iPhone and a real Android phone, with the app installed.

### What the screens say

| Do | Expect |
|---|---|
| Open a new install, or press **Settings → Delete everything** (save a backup first) | On the first screen, **Example** stands under the ring, clear of the ring and the title. It stays when you press a part of the ring |
| The same with large text (Android **Font size**, iPhone **Larger Text**), and with the phone on its side | **Example** still shows, or there is no room for the ring and neither shows |
| On an iPhone or iPad: **Settings → Dhanika on your devices** | No "iPhone and iPad" row, and nothing says the iPhone app is coming |
| On Android: the same screen | "iPhone and iPad" is listed, as coming to the App Store |
| **Settings → Your Google Sheet**, before and after connecting | At the top: transactions, accounts and categories with their limits are sent. Budgets, the monthly limit, repeating payments and settings are not |
| **Settings → Help**, "Can my phone and my computer share the same data?" | The answer starts with "Partly" and names what stays on each device |
| Switch the phone to a language you read, and open the four places above | The new words are in that language, read well and are not cut off |
| Switch the phone to French and go through Home, Settings and Help | Apostrophes read as `n'a`, with no `\` in front of them |

### A sheet and a second device

Use a sheet with made-up data. On the first device set a monthly limit, a limit for one category, a second budget and a repeating payment, add a transaction, and connect. Then connect a second device with nothing of its own.

The second device gets the transaction, the accounts, the categories and the category's limit. It gets no monthly limit, no second budget and no repeating payment, and keeps its own settings. To get those too: save a backup on the first device, restore it on the second, then connect.

### Amounts and the region's marks

The region is the device's: **Settings → General → Language & Region** on iPhone, **Settings → System → Languages** on Android. Try once with a region that writes `1,250.50` (India, United States) and once with one that writes `1.250,50` (Germany). Close and reopen Dhanika after changing it.

In the German region:

1. Add a transaction. The number pad shows `,` where it showed `.`. Type `125000,5`: the amount reads `125.000,5` (with rupees `1.25.000,5`). Save, open it, save again: the amount is the same.
2. Set a monthly limit of `12,50`. It is 12,50, not 1.250.
3. Add a loan with an interest rate of `7,5`. The account shows `7,50`.
4. Correct a bank balance by pasting `1.250,50`, then by pasting `1,250.50`. The field shows `1.250,50` both times, before saving. A balance of `-20,50` stays below zero.
5. In a limit, type `125000`: the field shows `125.000` (with rupees `1.25.000`). In an empty limit, type `1.250`: it shows `1,25`, because a typed `.` or `,` is the decimal mark and a third decimal does nothing. Pasting `1.250` gives `1.250`, and pasting `1,250` changes nothing, because here that would be three decimals.
6. Look at a widget on the Home Screen after changing a transaction: it uses the same marks.
7. Edit an account or a limit that has cents: the field shows `250,50`. Type one more `0` at the end: nothing happens.
8. Add an account: the amount field is empty, not `0`. Save it empty: the balance is 0.

In the Indian or US region: typing `125000.5` in a limit shows `1,25,000.5` with rupees and `125,000.5` with dollars. With the currency set to **Japanese yen**, an amount field takes no decimals. The interest rate still takes them.

With the currency set to **Japanese yen** (Settings): the number pad has no decimal key. An amount saved with cents before the change still shows them, and stays the same when its note is edited and saved. Delete on the pad takes the cents away digit by digit.

In Arabic, the minus stays to the left of the number, as in `-1,250`. With an Arabic, Hindi or Bengali number keyboard, digits typed in that script appear as `0` to `9`.

For CSV files, see [CSV import](#csv-import).

### Amount fields

The typed amount fields are the monthly, category and budget limits, the limit in the welcome steps, the repeating payment, **Correct balance**, and on the account form the opening balance, the monthly amount and the interest rate. Try the Indian region, so `125000` reads `1,25,000`. A field that can go below zero (Correct balance, and the opening balance of Cash and Bank) has a `±` button.

On an iPhone:

| What | Do | Expect |
|---|---|---|
| Keyboard | Press each amount field, also the opening balance of a Bank account | The number keyboard opens, never the letter keyboard |
| Minus | In Correct balance, press `±` twice | A `-` appears and goes. The keyboard stays open |
| Closing it | Press **Done** in the field, in a sheet and on the account form | The keyboard closes and the amount stays |
| Paste | Copy `1,250.50` in Notes, select all in the field, paste | It reads `1,250.50` at once, before saving |
| Cursor | Type `125000`, press between `2` and `5`, type `9`, then delete twice | `12,95,000`, then `15,000` with the cursor after the `1` |
| Screen reader | Turn on VoiceOver and go to the field and `±` | It says the label and the grouped amount, "Below zero" when it is, and `±` is called "Below zero" |

On Android:

| What | Do | Expect |
|---|---|---|
| Keyboard | Press each amount field, also the opening balance of a Bank account | The number keyboard opens |
| Minus | In Correct balance, press `±` twice, then type `-` if the keyboard has it | A `-` appears and goes both ways |
| Closing it | Use the Back gesture or the keyboard's own tick | The keyboard closes and the amount stays. There is no **Done** button |
| Paste | Copy `1.250,50`, select all in the field, paste | It reads `1,250.50` at once |
| Cursor | Type `125000`, press between `2` and `5`, type `9`, then delete twice | `12,95,000`, then `15,000` with the cursor after the `1` |
| Screen reader | Turn on TalkBack and go to the field and `±` | It says the label and the grouped amount, and "Below zero" when it is |

### Leaving a short form

The short forms are those that open in a sheet: a limit, a tag, a budget, a category, a repeating payment, **Correct balance**, the safety net, and an account added from the welcome steps or a transaction. Try **add a budget** (Budget → the budget's name → **New budget**).

| Do | Expect |
|---|---|
| Open the form and press outside it | It closes at once |
| Type a name, then press outside | "Leave without saving?" with "What you typed will be lost." The form stays behind it |
| Press **Keep editing** | The form is as it was, the name still there |
| Type, then drag the sheet down by its handle | It springs back and asks |
| Type, then use Back (Android) | It asks. Back once more goes back to the form |
| Press **Leave** | Both close, nothing is saved |
| Type, then press **Cancel** | It closes at once |
| Type a name and delete it again, then press outside | It closes at once, as nothing is lost |

With the keyboard open, the first Back or drag may only close the keyboard. That loses nothing.

### CSV import

Open a file with **Settings → Backup and import → Import CSV**. To make one, save the lines below as a text file ending in `.csv`. Look at the sheet, then press **Cancel**, so each case starts from the same data. The region does not change how a file is read. It only changes how the sheet shows the amounts.

A comma between the columns and a decimal point:

```
Date,Amount,Note
2026-12-01,12.50,a
2026-12-01,"1,250.50",b
2026-12-01,"1,250",c
```

A semicolon between the columns and a decimal comma:

```
Date;Amount;Note
2026-12-01;12,50;a
2026-12-01;1.250,50;b
2026-12-01;1.250;c
```

Could be read two ways:

```
Date;Amount;Note
2026-12-01;1,250;a
2026-12-02;300;b
```

One line that doesn't fit the others:

```
Date;Amount;Note
2026-12-01;12,50;a
2026-12-02;7,25;b
2026-12-03;4.50;c
```

| File | Expect |
|---|---|
| Decimal point | 3 to add, no question. After adding: 12.50, 1,250.50 and 1,250 |
| Decimal comma | 3 to add, no question. After adding: 12.50, 1,250.50 and 1,250 |
| Two ways | A question with two choices, `1,250` as 1,250 and as 1.25, neither chosen. **Add them** is off until one is pressed. The number to add then shows. After adding, the amount is the one chosen |
| Doesn't fit | 2 to add, and "Lines that can't be read: 4" |
| The app's own export | Export, then import that file: no question, and nothing new to add. After **Delete everything** (or on a second device), importing it brings the same amounts, times and tags |
| Two ways, in yen | With the currency set to **Japanese yen**, open the two-ways file: no question, because yen has no cents. `1,250` is read as 1,250 |

Also try the two-ways file with a screen reader: each choice is a radio button, and neither is selected at first.

### The first release that looks for new versions

The web app people have today does not look for new versions, so it shows no line for this release. It takes the new one when it is next opened with a connection. Before the release, add a transaction in the app on your phone's Home Screen (from [dhanika.eknath.dev](https://dhanika.eknath.dev)). After it, close and reopen the app, twice if the old version still shows: the transaction is there and **Settings** shows the new commit. The line appears from the release after this one.

## Web app

In a browser on your computer, and on a phone where a step says so. Build the site and serve a copy of it on your computer:

```sh
./gradlew :webApp:wasmJsBrowserDistribution
rm -rf /tmp/dhanika-site && cp -R webApp/build/dist/wasmJs/productionExecutable /tmp/dhanika-site
python3 -m http.server 8000 --directory /tmp/dhanika-site
```

Then open `http://localhost:8000`. The web app follows the browser's first language and region.

### What the pages and screens say

| Do | Expect |
|---|---|
| Open `http://localhost:8000/privacy/` | "Last changed 26 December 2026" and what changed. Sections 2 and 4 say a sheet gets transactions, accounts and categories, and not budgets, repeating payments or settings. The table's cells line up, also in a narrow window |
| Open `/terms/`, section 3 | A connected sheet is not said to hold everything |
| Open `/support/` | The same, under the Android test, "Using it on several devices" and "Your data" |
| Open the app in a browser that has no Dhanika data | **Example** stands under the ring, also in a short, wide window |
| **Settings → Dhanika on your devices**, on a computer | "iPhone and iPad" is listed, as coming to the App Store |
| **Settings → Your Google Sheet** | What is sent and what is not, at the top |

### Amounts

Run the steps in [Amounts and the region's marks](#amounts-and-the-regions-marks) here too. Then try the fields in a desktop browser, and in the copy saved to an iPhone's Home Screen:

| What | Do | Expect |
|---|---|---|
| Keyboard | On a phone, press an amount field | A number keyboard opens |
| Minus | In Correct balance, press `±`, and on a computer also type `-` | A `-` appears and goes |
| Closing it | On an iPhone, look above the keyboard | Safari's own **Done** closes it. The app shows no button of its own here. If there is no way to close it, report it |
| Paste | Paste `₹ 1,250.50` into an empty field | It reads `1,250.50`. Pasting `hello` changes nothing |
| Cursor | Type `125000`, click between `2` and `5`, type `9`, then press Backspace twice | `12,95,000`, then `15,000` with the cursor after the `1` |
| Screen reader | With VoiceOver, go to the field | It says the label and the grouped amount. Compose for the web has thin screen reader support, so note what it leaves out |

### Leaving a short form in a wide window

Try [Leaving a short form](#leaving-a-short-form) in a wide window too, with Escape where the phone uses Back.

### The browser keeping your data

Open **Settings → Backup and import**.

| Where | Expect |
|---|---|
| A Chrome or Edge window where the site was never used much | Under **Backup**, in red: "This browser may clear what Dhanika keeps here…" |
| The same after installing Dhanika as an app, or bookmarking it, then reloading | Often the words are gone, because the browser agreed. The browser decides this by itself |
| Firefox | It asks whether the site may store data. **Allow**, then open the screen again: no words. **Block**: the words show |
| The Android, iOS and desktop apps | Never any words |

The page must still open as fast as before, also while Firefox's question is unanswered.

### A new version of the web app

A web app that is open says when another version is published, and offers to **Reload**. It looks when it comes back into view, and every half hour. The development run (`wasmJsBrowserDevelopmentRun`) publishes no version, so it never shows the line.

1. Open `http://localhost:8000`, set up, and add a transaction you will recognise. Reload once, so the app is kept for offline use. **Settings** ends with the version and commit.
2. Raise `MARKETING_VERSION` in `version.properties` (say to `1.0.1`, and don't commit it). In a second terminal, run the first two commands above again.
3. Go to another tab and back. On Home: "A new version of Dhanika is ready." with **Reload**. The page does not reload by itself.
4. Open **Add transaction**, then a form in a sheet (the monthly limit), then **Add account**: no line on any of them. It is back once they are closed.
5. Stop the server, close the tab and open the address again. The old version opens with your transaction, and says nothing.
6. Start the server again and reload. The new version opens: **Settings** shows `1.0.1`, the transaction is there, and no line shows.
7. Stop the server and reload once more. The new version opens with no connection.

To see the line and press **Reload** itself, do steps 2 to 4 again with `1.0.2`, press **Reload**, and check the version and the transaction. Then put `version.properties` back with `git checkout version.properties`.

In search, type `version` or `update`: the answer is the running version.

On an Android phone or emulator, also try it installed: run `adb reverse tcp:8000 tcp:8000`, then install the app from Chrome, and follow [the Home Screen steps](#the-web-app-on-a-home-screen).

## iPhone simulator

Open `iosApp/iosApp.xcodeproj` in Xcode and run it on a simulator.

### What the app says

| Do | Expect |
|---|---|
| Run it on a new simulator, or press **Settings → Delete everything** | **Example** stands under the ring. Try a small iPhone, a large one and an iPad, upright and on the side |
| **Settings → Dhanika on your devices**, on an iPhone and on an iPad | Android, Mac, Windows and Linux. No "iPhone and iPad" row |
| **Settings → Your Google Sheet** | What is sent and what is not, at the top |

### Amounts in the simulator

Show the on-screen keyboard first (**I/O → Keyboard → Toggle Software Keyboard**, ⌘K). Without it there is no **Done** button. Then run the iPhone rows of [Amount fields](#amount-fields). The simulator has no VoiceOver, so try that row on a phone.

### What the system draws: switch, alert, sheet, calendar, choice menu

Tests don't see these on iOS. Run on an iPhone and on an iPad simulator. For the gallery, add `--components` under **Product → Scheme → Edit Scheme → Run → Arguments** in a debug run, and take it out afterwards.

| Do | Expect |
|---|---|
| Gallery: **Open a sheet** | A system sheet in the gallery's colours, with the switch visible in it, and it switches. Drag it down, open it again, press outside it (iPad) |
| **Open a long sheet**, scroll down and back up | **Done** stays in view. Scrolling back up does not drag the sheet away |
| In it, press the text field | The keyboard opens, and the field and **Done** can still be reached |
| In it, **Ask above the sheet** | The system's alert lies above the sheet. One answer counts once, and the sheet stays |
| **Open a sheet that asks first**, drag it down, then press outside it | It stays, and a second sheet asks. **Stay** keeps the first, **Leave** closes both, and it can be opened again |
| **Pick a day in a sheet**, and the calendar on the page | The system's calendar, in the light or dark of the gallery, not cut off at the bottom. A pressed day is the day that shows after "Chosen". Pressing the chosen day again closes the sheet |
| Set the simulator to a far time zone (**Settings → General → Date & Time**), pick the 1st of a month | The same day |
| **ChoiceMenu** | A button with the chosen name, whole and not clipped. The menu marks the chosen one. With nothing chosen the button says what it is for |
| App: **Add transaction** → date; **Budget → name → New budget** with **Leave** and **Keep editing**; a budget's list | As on Android, and nothing typed is lost without a question |
| App: **Add transaction** → account → **Add account** | The list of accounts goes, and the short form for a new one opens and stays |
| App: **Add transaction** → time, then turn the hour wheel down and up with a finger | The wheel turns, and the sheet does not come down with it |
| App: a short question, such as **Settings → Delete everything** | It is a sheet at full height with little in it. Judge whether that reads well |
| App: **Settings → Lock** on, open a sheet with amounts, go to the list of open apps, then leave the app for over a minute and come back | The list shows the sheet empty. On return the lock screen shows, and no sheet lies above it. After unlocking, the sheet is back or closed, never empty and stuck |
| **Settings → Accessibility → Larger Text** at the largest, then all of the above | Words wrap or scroll, and no button is out of reach |
| **Reduce Motion** on | Nothing of ours springs; the system's own parts move as the system's do |
| On a real phone with VoiceOver: each of the five | Each is reached, named, and says its state. A sheet keeps VoiceOver inside it |

### The web app on a Home Screen

The data of a Home Screen app is its own, apart from the browser's. The simulator reaches `localhost`: serve the site as under [Web app](#web-app), open the address in the simulator's Safari, **Share → Add to Home Screen**, and open Dhanika from the icon.

Set up and add a transaction, close the app and open it once more. Publish a new version as in step 2 of [A new version of the web app](#a-new-version-of-the-web-app), then switch to another app and back. The line shows. Press **Reload**: the new version opens and the transaction is there. Then try steps 5 to 7, closing the app from the app switcher instead of the tab.
