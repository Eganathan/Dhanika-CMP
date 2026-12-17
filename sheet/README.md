# Dhanika in your own Google Sheet

Optional. Your transactions, categories and accounts are kept in a Google Sheet that you own, so your devices can share them and you can open them as a spreadsheet. Nobody else has a copy. Dhanika works without it.

**Status: built and tested against a stand-in for Google.** Try it with made-up data first.

| File | What it does |
|---|---|
| `DhanikaSheetTabs.gs` | The list of tabs and columns |
| `DhanikaSheetSync.gs` | Answers the app: takes its changes, gives it those of other devices and those you made by hand |
| `DhanikaSheetSetup.gs` | Makes the tabs, the Month and Year views and the Dhanika menu |

## Set it up

1. Make an empty Google Sheet. Open **Extensions > Apps Script**.
2. Make three script files named as above (**+ > Script**, without `.gs`) and paste each one in. Delete the `Code.gs` that was there. Save.
3. Close the sheet and open it again. Choose **Dhanika > Set up, or repair**. Google asks for permission the first time, and warns that it hasn't verified the app: it is your own script. Choose **Advanced > Go to** your project. It asks for this one sheet, not all of yours.
4. Choose **Dhanika > Test this sheet**. It should say that everything works.

To connect a device:

5. In Apps Script choose **Deploy > New deployment > Web app**, with **Execute as: Me** and **Who has access: Anyone**. Copy the Web app URL. "Anyone" lets the app reach the script. Without your secret key it gets nothing.
6. Choose **Dhanika > Connect a device**, paste that URL, and paste the code it shows into the app, under **Settings > Your Google Sheet**. Keep the code to yourself.

## Working in the sheet

- **Change or add** rows freely. A new row needs a date, an amount, a category and an account.
- **Delete** with the box in the Delete column. If a row just disappears, the app asks before it deletes it too.
- **Check** says what is wrong with a row. Until it is right, the app keeps the last good version.
- **Month** and **Year** are only views. Change the date in `Month!B1` or the year in `Year!G1`.
- Move columns or add your own in the three tabs. Don't rename ours. The Month and Year views expect Transactions in its first order.

To change the script later, paste the new files and choose **Deploy > Manage deployments > edit > New version**. A new deployment would have another address.

Tests: `node --test sheet/tests/*.test.mjs` from the repository. `RUNS=3000` makes the random one much longer.
