# Try by hand

What tests can't show, to try on a real screen.

## Amounts and the region's marks

The region is the device's: **Settings → General → Language & Region** on iPhone and Mac, **Settings → System → Languages** on Android. The web app follows the browser's first language. Try once with a region that writes `1,250.50` (India, United States) and once with one that writes `1.250,50` (Germany). Close and reopen Dhanika after changing it.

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

**CSV:** see [CSV import](#csv-import).

## Amount fields on each device

The typed amount fields are the monthly, category and budget limits, the limit in the welcome steps, the repeating payment, **Correct balance**, and on the account form the opening balance, the monthly amount and the interest rate. Try the Indian region, so `125000` reads `1,25,000`. A field that can go below zero (Correct balance, and the opening balance of Cash and Bank) has a `±` button.

### iPhone

| What | Do | Expect |
|---|---|---|
| Keyboard | Press each amount field, also the opening balance of a Bank account | The number keyboard opens, never the letter keyboard |
| Minus | In Correct balance, press `±` twice | A `-` appears and goes. The keyboard stays open |
| Closing it | Press **Done** in the field, in a sheet and on the account form | The keyboard closes and the amount stays |
| Paste | Copy `1,250.50` in Notes, select all in the field, paste | It reads `1,250.50` at once, before saving |
| Cursor | Type `125000`, press between `2` and `5`, type `9`, then delete twice | `12,95,000`, then `15,000` with the cursor after the `1` |
| Screen reader | Turn on VoiceOver and go to the field and `±` | It says the label and the grouped amount, "Below zero" when it is, and `±` is called "Below zero" |

### Android

| What | Do | Expect |
|---|---|---|
| Keyboard | Press each amount field, also the opening balance of a Bank account | The number keyboard opens |
| Minus | In Correct balance, press `±` twice, then type `-` if the keyboard has it | A `-` appears and goes both ways |
| Closing it | Use the Back gesture or the keyboard's own tick | The keyboard closes and the amount stays. There is no **Done** button |
| Paste | Copy `1.250,50`, select all in the field, paste | It reads `1,250.50` at once |
| Cursor | Type `125000`, press between `2` and `5`, type `9`, then delete twice | `12,95,000`, then `15,000` with the cursor after the `1` |
| Screen reader | Turn on TalkBack and go to the field and `±` | It says the label and the grouped amount, and "Below zero" when it is |

### Web app

Try it in a desktop browser, and in the copy saved to an iPhone's Home Screen.

| What | Do | Expect |
|---|---|---|
| Keyboard | On a phone, press an amount field | A number keyboard opens |
| Minus | In Correct balance, press `±`, and on a computer also type `-` | A `-` appears and goes |
| Closing it | On an iPhone, look above the keyboard | Safari's own **Done** closes it. The app shows no button of its own here. If there is no way to close it, report it |
| Paste | Paste `₹ 1,250.50` into an empty field | It reads `1,250.50`. Pasting `hello` changes nothing |
| Cursor | Type `125000`, click between `2` and `5`, type `9`, then press Backspace twice | `12,95,000`, then `15,000` with the cursor after the `1` |
| Screen reader | With VoiceOver, go to the field | It says the label and the grouped amount. Compose for the web has thin screen reader support, so note what it leaves out |

In the iPhone simulator, show the on-screen keyboard first (**I/O → Keyboard → Toggle Software Keyboard**, ⌘K). Without it there is no **Done** button. The simulator has no VoiceOver, so try that on a phone.

In Arabic, the minus stays to the left of the number, as in `-1,250`. With an Arabic, Hindi or Bengali number keyboard, digits typed in that script appear as `0` to `9`.

## Leaving a short form

The short forms are those that open in a sheet: a limit, a tag, a budget, a category, a repeating payment, **Correct balance**, the safety net, and an account added from the welcome steps or a transaction. Try **add a budget** (Budget → the budget's name → **New budget**) on a phone, and once in a wide window.

| Do | Expect |
|---|---|
| Open the form and press outside it | It closes at once |
| Type a name, then press outside | "Leave without saving?" with "What you typed will be lost." The form stays behind it |
| Press **Keep editing** | The form is as it was, the name still there |
| Type, then drag the sheet down by its handle | It springs back and asks |
| Type, then use Back (Android) or press Escape (computer) | It asks. Back or Escape once more goes back to the form |
| Press **Leave** | Both close, nothing is saved |
| Type, then press **Cancel** | It closes at once |
| Type a name and delete it again, then press outside | It closes at once, as nothing is lost |

With the keyboard open on a phone, the first Back or drag may only close the keyboard. That loses nothing.

## The browser keeping your data

Web app only. Open **Settings → Backup and import**.

| Where | Expect |
|---|---|
| A Chrome or Edge window where the site was never used much | Under **Backup**, in red: "This browser may clear what Dhanika keeps here…" |
| The same after installing Dhanika as an app, or bookmarking it, then reloading | Often the words are gone, because the browser agreed. The browser decides this by itself |
| Firefox | It asks whether the site may store data. **Allow**, then open the screen again: no words. **Block**: the words show |
| The Android, iOS and desktop apps | Never any words |

The page must still open as fast as before, also while Firefox's question is unanswered.

## A new version of the web app

A web app that is open says when another version is published, and offers to **Reload**. It looks when it comes back into view, and every half hour. To try a real update on your computer, build the site and serve a copy of it:

```sh
./gradlew :webApp:wasmJsBrowserDistribution
rm -rf /tmp/dhanika-site && cp -R webApp/build/dist/wasmJs/productionExecutable /tmp/dhanika-site
python3 -m http.server 8000 --directory /tmp/dhanika-site
```

The development run (`wasmJsBrowserDevelopmentRun`) publishes no version, so it never shows the line.

### In a browser

1. Open `http://localhost:8000`, set up, and add a transaction you will recognise. Reload once, so the app is kept for offline use. **Settings** ends with the version and commit.
2. Raise `MARKETING_VERSION` in `version.properties` (say to `1.0.1`, and don't commit it). In a second terminal, run the first two commands above again.
3. Go to another tab and back. On Home: "A new version of Dhanika is ready." with **Reload**. The page does not reload by itself.
4. Open **Add transaction**, then a form in a sheet (the monthly limit), then **Add account**: no line on any of them. It is back once they are closed.
5. Stop the server, close the tab and open the address again. The old version opens with your transaction, and says nothing.
6. Start the server again and reload. The new version opens: **Settings** shows `1.0.1`, the transaction is there, and no line shows.
7. Stop the server and reload once more. The new version opens with no connection.

To see the line and press **Reload** itself, do steps 2 to 4 again with `1.0.2`, press **Reload**, and check the version and the transaction. Then put `version.properties` back with `git checkout version.properties`.

In search, type `version` or `update`: the answer is the running version.

### On a Home Screen app

The data of a Home Screen app is its own, apart from the browser's. Use the iPhone simulator, which reaches `localhost`: open the address in its Safari, **Share → Add to Home Screen**, and open Dhanika from the icon. On an Android phone or emulator, run `adb reverse tcp:8000 tcp:8000`, then install the app from Chrome.

Set up and add a transaction, close the app and open it once more. Publish a new version as in step 2, then switch to another app and back. The line shows. Press **Reload**: the new version opens and the transaction is there. Then try steps 5 to 7, closing the app from the app switcher instead of the tab.

### The first release with this

The app people have today does not look for new versions, so it shows no line for this release. It takes the new one when it is next opened with a connection. Before the release, add a transaction in the app on your phone's Home Screen (from [dhanika.eknath.dev](https://dhanika.eknath.dev)). After it, close and reopen the app, twice if the old version still shows: the transaction is there and **Settings** shows the new commit. The line appears from the release after this one.

## CSV import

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
