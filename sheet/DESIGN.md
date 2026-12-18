# How the sheet syncs

The device is the source of truth for its screens. The sheet is where devices meet. No server of ours, and no account with us.

## Decisions (after the [Table Spec](https://qref.eknath.dev/specs/table-spec/))

| Decision | Choice |
|---|---|
| Tables | Transactions, Categories, Accounts, defined once in `DhanikaSheetTabs.gs`. One list for all years: a tab per month or year would move a row when its date changes |
| IDs | UUIDs made by the device, in a hidden column |
| System fields | Revision, changed, created and deleted, in the hidden tab `_dhanika`, with each row as it was last agreed on |
| Dates, times | Real dates, so people and formulas can use them. Times as text, `13:30` |
| Money | A number with two decimals in the sheet, whole paise everywhere else |
| Links | By name in the sheet, by ID everywhere else. A category in use can't be deleted |
| Unknown fields | Kept, though the Table Spec refuses them: an older script must not lose what a newer app sends |
| Access | Whoever has the key. No key, no data |
| Encryption | None, so the sheet can be read |
| Limits | 500 changes in a question, 1,000 records in an answer, 5,000 characters in a note |

## A sync

1. When the app opens it sends the **stamp** of its last sync: when the sheet was last updated, by a sync or by hand, and how many rows it has. The same stamp means nothing to fetch. Once a day it syncs fully anyway.
2. Otherwise it sends its changes and the last revision it knows. The script first takes in edits made by hand, then the changes, and answers with everything after that revision.
3. The answer has the number of records and the sums. The app says "in sync" only when its own are the same. If they differ, it fetches everything once.

Revisions are numbered as changes **arrive**. Fetching by "changed after" would miss what an offline device sends late.

## How often it talks to the sheet

The app is the one source of truth. Every screen reads what is on the device; the sheet holds a copy for your other
devices and for you to read. It is one person's script on their own Google account, with Google's daily limits, so the
app asks it as little as it can:

| When | What it does |
|---|---|
| Something changed here (added, edited, deleted) | Sends it 5 seconds after the last change, in one call |
| The app opens or comes back, nothing waits here | Asks "anything new?" only if it hasn't asked in the last 15 minutes |
| The last sync is more than a day old | A whole sync |
| The app goes away with changes waiting | Sends them |
| You press Sync now | Always asks |
| Anything else | Nothing |

"Anything new?" is one small call that compares a stamp: when nothing changed in the sheet, nothing else is read.

## In the app: one layer, after Kepty

The [Kepty spec](https://qref.eknath.dev/specs/kepty/) is the model. Screens read and write the database through `Ledger`, as now, and know nothing about the sheet. One `SheetSync` beside it does all the syncing. Nothing else calls the network.

- **Saving never waits.** It goes into the database, and the database marks the row as waiting.
- **One sync at a time.** Asking again while one runs joins it.
- **When:** the app opens or comes back (the quick look first), some seconds after the last change, so ten quick entries are one sync, when the app is left, and when somebody presses **Sync now**.
- **Sync now** shows what there is to do: "3 changes to send", "Syncing", "In sync, 2 minutes ago", or what went wrong. It always syncs fully, without the quick look.
- **Sync by itself** can be turned off. Then only the button syncs.
- Offline or a failure: the changes keep waiting, and it tries again at the next of these moments.

Kepty 0.1 leaves out writes that wait to be sent. This is that part, and what we learn goes back into the spec.

## Connecting after months without a sheet

The usual case: somebody uses the app for a long time and connects later.

- The app gives every record a UUID and a time of change from its first day, connected or not. Those that exist get theirs when the app is updated.
- The first sync sends everything, in parts. Stopped halfway, it goes on where it was. The app shows how far it is.
- If the sheet already has transactions, the app asks before it **puts both together**. For only what is in the sheet, save a backup, choose Delete everything and connect then. Categories and accounts of one name become one, but the same purchase typed on two devices stays two.
- A backup keeps the UUIDs. Otherwise a phone restored from a backup would send everything a second time.
- Made-up demo data is never sent.
- Delete everything and Restore a backup let go of the sheet first, so clearing one device never clears the sheet.

## Who wins

The newest change of a record, as a whole. A device adds 1 to the time of the version it replaces, so a wrong clock can't make a later edit lose, and a time ahead of Google's is taken as now. An edit that is newer than a deletion brings the record back. Two devices that each made "Food" get one Food. Two accounts of one name that both hold money stay two.

## When it stops halfway

- The app keeps a change until an answer says it arrived. Sending it twice does no harm.
- The script marks that it is writing, and takes the mark off at the end. While the mark is there, no quick look says "the same", and the next sync finishes the work.
- Going back to an older version of the sheet is noticed, and every device then compares everything.

## Not promised

- The small moment between reading and writing: somebody who sorts the sheet then is noticed, but an edit of a cell that is being written can be lost.
- Edits that Google's `onEdit` doesn't hear of and that leave the number of rows as it was are found by the daily full sync.

## Still to do

Settings (currency, monthly limit, first day of the month), budgets and repeating payments. Repeating ones need an ID made from the payment and its day, so two devices don't both add this month's rent. `tests/device.mjs` is what the app has to do. Ktor has to follow Google's 302 answer to a POST with a GET.
