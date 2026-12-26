# Dhanika in your own Google Sheet

Optional. Your transactions, categories and accounts are kept in a Google Sheet that you own, so your devices can share them and you can open them as a spreadsheet. Nobody else has a copy. Dhanika works without it.

Categories go with their limits. Budgets, the monthly limit, repeating payments and settings are **not** sent: each device keeps its own, and a new device doesn't get them from the sheet. To move them, restore a backup on the new device before you connect it.

**Status: built and tested against a stand-in for Google.** Try it with made-up data first.

| File | What it does |
|---|---|
| `DhanikaSheetTabs.gs` | The list of tabs and columns |
| `DhanikaSheetSync.gs` | Answers the app: takes its changes, gives it those of other devices and those you made by hand |
| `DhanikaSheetSetup.gs` | Makes the tabs, the Month and Year views and the Dhanika menu |

## Set it up

The short way, from a copy of the Dhanika sheet with the script already in it:

1. In Dhanika open **Settings > Your Google Sheet** and choose **Make my copy**, or open [this link](https://docs.google.com/spreadsheets/d/1WjT9Ef22IbPiy9xOqdDdq2a5mDSB3mOYbOq3OJljgfk/copy). Google makes a copy in your Drive.
2. In your copy choose **Extensions > Apps Script**, then **Deploy > New deployment**. Pick **Web app**, set **Who has access: Anyone**, choose **Deploy**, and copy the **Web app** URL. Google warns that it hasn't verified the app: it is your own copy, so choose **Advanced > Go to** your project.
3. Back in the sheet choose **Dhanika > Connect a device** and paste the URL. The first time it makes the tabs and a secret key that belongs to this copy alone. Copy the code it shows. It remembers the URL, so the next device only needs the code.
4. Paste the code in Dhanika and choose **Connect**.

If a step goes wrong, the long way below says more about each one.

### The long way, from an empty sheet

1. Make an empty Google Sheet. Open **Extensions > Apps Script**.
2. Make three script files named as above (**+ > Script**, without `.gs`) and paste each one in. Delete the `Code.gs` that was there. Save.
3. Close the sheet and open it again. Choose **Dhanika > Set up, or repair**. Google asks for permission the first time, and warns that it hasn't verified the app: it is your own script. Choose **Advanced > Go to** your project. It asks for this one sheet, not all of yours.
4. Choose **Dhanika > Test this sheet**. It should say that everything works.

To connect a device:

5. In Apps Script choose **Deploy > New deployment**. Click the gear beside "Select type" and choose **Web app**. Set **Execute as: Me** and **Who has access: Anyone**, not "Anyone with Google account", which the app can't get through. Choose **Deploy**.
6. Copy the URL under **Web app**. It ends in `/exec`. The Library URL and the deployment ID aren't needed. "Anyone" only lets the app reach the script: without your secret key it gets nothing.
7. In the sheet choose **Dhanika > Connect a device** and paste that URL. Copy the code it shows, which starts with `dhanika:`. Keep it to yourself: whoever has it can read and change your sheet.
8. In Dhanika open **Settings > Your Google Sheet**, paste the code and choose **Connect**. A Sync button appears on Home.

If something goes wrong:

- **No Dhanika menu:** reload the sheet and wait a few seconds. If it still isn't there, the script isn't part of this sheet: open Apps Script from the sheet's own Extensions menu.
- **"Google doesn't let Dhanika in":** the deployment's access isn't **Anyone**. Change it under **Deploy > Manage deployments**.
- **"The sheet doesn't accept this code":** choose **Connect a device** again for a new one.
- **Example data:** Dhanika doesn't connect while it shows the made-up year. Choose to start with your own money first.
- **The browser version** can be open in one tab at a time.

## Working in the sheet

- **Change or add** rows freely. A new row needs a date, an amount, a category and an account.
- **Delete** with the box in the Delete column. If a row just disappears, the app asks before it deletes it too.
- **Check** says what is wrong with a row. Until it is right, the app keeps the last good version.
- **Month** and **Year** are only views. Change the date in `Month!B1` or the year in `Year!G1`.
- Move columns or add your own in the three tabs. Don't rename ours. The Month and Year views expect Transactions in its first order.

To change the script later, paste the new files and choose **Deploy > Manage deployments > edit > New version**. A new deployment would have another address.

Tests: `node --test sheet/tests/*.test.mjs` from the repository. `RUNS=3000` makes the random one much longer.

## Moving an old sheet

For a budget sheet with a tab for each month, such as "Dec 2025". `DhanikaMoveFromOldSheet.gs` only reads it, and adds one tab, "For Dhanika".

1. In the **old** sheet open **Extensions > Apps Script**, add a script file named `DhanikaMoveFromOldSheet`, paste the file in and save.
2. Reload the old sheet and choose **Move to Dhanika > List what would move**.
3. It shows the total spent and received for each month. Compare them with your months. The tab lists every transaction, the cell it came from, and in **Check** what to look at, such as a date it had to guess.
4. Where it looks right, copy columns A to I from row 2 down, and paste them below the last row of **Transactions** in Dhanika's sheet. Then sync in the app.

Every expense becomes "Other" in the account "Cash", tagged "Old sheet". Income named like salary becomes "Salary", the rest "Other income". An opening balance isn't income and is left out, and so are liabilities, investments and a separate Home Expenses block, whose total is already a line of the main list. Change categories and accounts in the sheet, or later in the app.
