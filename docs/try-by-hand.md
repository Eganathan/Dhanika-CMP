# Try by hand

What tests can't show, to try on a real screen.

## Amounts and the region's marks

The region is the device's: **Settings → General → Language & Region** on iPhone and Mac, **Settings → System → Languages** on Android. The web app follows the browser's first language. Try once with a region that writes `1,250.50` (India, United States) and once with one that writes `1.250,50` (Germany). Close and reopen Dhanika after changing it.

In the German region:

1. Add a transaction. The number pad shows `,` where it showed `.`. Type `125000,5`: the amount reads `125.000,5` (with rupees `1.25.000,5`). Save, open it, save again: the amount is the same.
2. Set a monthly limit of `12,50`. It is 12,50, not 1.250.
3. Add a loan with an interest rate of `7,5`. The account shows `7,50`.
4. Correct a bank balance by pasting `1.250,50`, then by pasting `1,250.50`. Both are 1.250,50. A balance of `-20,50` stays below zero.
5. In a limit, type `1.250`: it is 1250. Type `1,250`: it is refused, because here that would be three decimals.
6. Look at a widget on the Home Screen after changing a transaction: it uses the same marks.
7. Edit an account or a limit that has cents: the field shows `250,50`, not `250.50`. Type one more `0` at the end and save: it is refused, not read as 250.500.

In the Indian or US region: `1,250.5` is 1250.50, and `12,50` is 12.50.

With the currency set to **Japanese yen** (Settings): the number pad has no decimal key. An amount saved with cents before the change still shows them, and stays the same when its note is edited and saved. Delete on the pad takes the cents away digit by digit.

**CSV:** export, then import the same file: nothing is added twice. The file still writes `1250.50`. A file with `"12,50"` in the Amount column is read as 12.50.

## Not done yet

The text fields (limits, budgets, balances, rates, repeating payments) still show what is typed as it is: they don't add the grouping, and still accept a typed decimal in yen. Until they do, a grouping mark typed by hand is read as in step 5.
