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

**CSV:** export, then import the same file: nothing is added twice. The file still writes `1250.50`. A file with `"12,50"` in the Amount column is read as 12.50.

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
