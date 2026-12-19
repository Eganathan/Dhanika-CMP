# Dhanika on Google Play: everything the listing asks for

Each section follows the Play Console, in the order it asks. Copy the text in the boxes as it is.
Checked against the app on 19 December 2026 (version 1.0.0, version code 1).

## The app

| Field | Value |
|---|---|
| App name | `Dhanika: The Money Manager` (26 of 30 characters) |
| Package name | `dev.eknath.dhanika` (can never change) |
| Default language | English (United States), `en-US` |
| App or game | App |
| Free or paid | Free (can't be changed to paid later) |
| Category | Finance |
| Tags | Budget, Expense tracker, Personal finance, Money manager (pick up to 5 that Play offers) |
| Minimum Android | 8.1 (API 27) |
| Target Android | API 37 |

## Store listing

### App name

```
Dhanika: The Money Manager
```

### Short description (80 characters at most)

```
See what's left to spend. Budgets, accounts and tags, private on your phone.
```

### Full description (4,000 characters at most)

```
Dhanika shows what is left to spend this month, and this week. Add an expense in a few seconds, set a limit for the month or for a category, and see where the money went.

No sign-up. No ads. No tracking. Your money stays on your phone.

WHAT'S LEFT, AT A GLANCE
• What is left to spend this month and this week, on the first screen
• A monthly limit, and budgets for each category
• A ring of where the money went: press a part to see its transactions

ADD IN SECONDS
• A number pad made for amounts, with your recent choices ready
• Accounts, categories and tags, so every expense lands in the right place
• Repeating payments, like rent and subscriptions, added for you, with a reminder the day before

ALL YOUR MONEY IN ONE PLACE
• Cash, bank accounts, cards, deposits, investments and loans
• Balances and net worth, kept up to date as you add

YOUR HOME SCREEN, YOUR WAY
• Design your own Home Screen widgets: choose what they show and where
• Shortcuts on the app icon to add an expense straight away

PRIVATE BY DESIGN
• Everything stays on your device. There is no Dhanika account and no Dhanika server
• App lock with your fingerprint, face or screen lock
• Reminders show a payment's name, never its amount

YOUR DATA, YOURS TO MOVE
• Save a backup file, and restore it on another phone
• Import and export transactions as a CSV file
• Optional: sync to a Google Sheet you own, through a script in your own Google account. Use Dhanika on your phone, your computer and the web, and read your data in the sheet

ON EVERY DEVICE
Dhanika also runs on iPhone, Mac, Windows, Linux and in any browser, at dhanika.eknath.dev.

Dhanika is made by one independent developer. Its code is public on GitHub, so anyone can see what it does. Ideas and problems are welcome as issues on GitHub, or by email.

Dhanika is a tool for keeping track of your own money. It does not give financial advice, and it is not connected to your bank.
```

### Graphics

| Asset | Size | Notes |
|---|---|---|
| App icon | 512 × 512 PNG, 32-bit, up to 1 MB | `webApp/src/wasmJsMain/resources/icon-512.png` is the right size. Play rounds the corners and adds the shadow itself, so the icon must fill the square |
| Feature graphic | 1024 × 500 PNG or JPEG, up to 15 MB | `distribution/feature-graphic.png`, drawn from `feature-graphic.html` (open it in Chrome and take a 1024 × 500 screenshot to change it) |
| Phone screenshots | 2 to 8, long side at most twice the short side, each side 320 to 3,840 px | `distribution/screenshots/phone-1.png` to `phone-7.png`, 1080 × 1920, in upload order. A phone's own screenshot (1080 × 2400) is too tall for Play, so `frame.py` puts each in a frame with a caption: `python3 distribution/screenshots/frame.py <folder of raw screenshots>` |
| 7-inch and 10-inch tablet screenshots | Up to 8 each | Optional, but Dhanika has a tablet layout, so worth showing |
| Video | YouTube link | Optional |

The 7 screenshots, in order: the welcome ring; Home; adding an expense; where the money went; budgets; accounts; day by day and the year. Worth adding later: the widget editor, and Settings with app lock and the Google Sheet.

Listing rules to keep: no "#1", "best", "free" or prices in the name, icon or screenshots; no emoji in the name; no testimonials without a name.

### Contact details

| Field | Value |
|---|---|
| Email (public) | `mail@eknath.dev` |
| Website | `https://dhanika.eknath.dev/` |
| Phone | Leave empty (optional) |

## App content (Policy → App content)

### Privacy policy

```
https://dhanika.eknath.dev/privacy/
```

Terms of use, if a form asks: `https://dhanika.eknath.dev/terms/`

### App access

Choose: **All functionality in my app is available without any special access.**
There is no login. Google Sheet sync needs the reviewer's own Google account and is optional; nothing else depends on it.

### Ads

Choose: **No, my app does not contain ads.**

### Content rating (IARC questionnaire)

| Question | Answer |
|---|---|
| Email for the rating | `mail@eknath.dev` |
| Category | All other app types (not a game, not social, not a news or reference app) |
| Violence, fear, sexual content, bad language | No |
| Controlled substances (drugs, alcohol, tobacco) | No |
| Gambling, simulated gambling, real-money betting | No |
| Users can interact or exchange content with each other | No |
| Shares the user's location with other users | No |
| Digital purchases | No |
| Unrestricted internet access (a web browser or search) | No |

Expected rating: Everyone / PEGI 3 / 3+.

### Target audience and content

| Question | Answer |
|---|---|
| Target age groups | **18 and over** only |
| Could the app appeal to children | No |

Choosing only 18+ keeps Dhanika out of the Families policy, which fits a money app.

### News app

No.

### Health apps

No health features.

### Government apps

No, not made by or for a government.

### Financial features declaration

Dhanika is a personal budgeting and expense tracker. It offers **no** banking, loans, payments, money transfers, investments, trading, insurance, crypto or credit scores, and it does not connect to a bank.
In the form, choose the option for personal finance management or budgeting if it is listed. If the form only lists regulated services (banking, loans, payments, investments, crypto), choose that the app provides **none** of them.
Accounts named "Investments" and "Loans" in Dhanika are only labels for money the person tracks by hand; Dhanika does not offer either.

### Advertising ID

Choose: **No**, the app does not use an advertising ID. (The built app asks for no `AD_ID` permission.)

### Data safety

Google counts any data sent off the device as collected, even to the person's own Google account. So the honest answers are below; they match section 3 of the privacy policy.

**Overview**

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **Yes** |
| Is all of the user data collected by your app encrypted in transit? | **Yes** (HTTPS only) |
| Which of the following methods of account creation does your app support? | **My app does not allow users to create an account** |
| Do you provide a way for users to request that their data is deleted? | **Yes**: in the app, Settings → Start again; the sheet is deleted in the person's Google Drive |

**Data types: collected**

| Data type | Collected | Shared | Processed ephemerally | Required or optional | Purposes |
|---|---|---|---|---|---|
| Financial info → Other financial info (amounts, accounts, budgets, categories, tags, notes) | Yes | No | No | **Optional** (only with Google Sheet sync turned on) | App functionality |

Everything else: **not collected**. That includes location, personal info (name, email, phone), messages, photos, contacts, audio, files, calendar, health, app activity, web browsing, app info and performance, and device or other IDs.

Why "not shared": the data goes to the person's own Google Sheet, which only they control, at their request. Nothing goes to the developer or any third party.

**Security practices to tick:** data is encrypted in transit; users can request that data be deleted.
Don't tick "Committed to follow the Families policy" (the app is 18+) or "Independent security review" (none was done).

## Permissions the app declares

| Permission | From | Why |
|---|---|---|
| `INTERNET` | Dhanika | Only to reach the Google Sheet the person connects |
| `POST_NOTIFICATIONS` | Dhanika | Payment reminders, if turned on |
| `RECEIVE_BOOT_COMPLETED` | Dhanika | Sets the reminders again after a restart |
| `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE` | Android's background-work library | Scheduling reminders and syncs; no foreground-service type is declared, so no extra Play declaration is needed |

No SMS, call log, contacts, location, camera, storage, accessibility or notification-listener permissions. None of these needs a declaration form.

## Release

| Field | Value |
|---|---|
| File | `Dhanika-google-play.aab` from the GitHub release of tag `v1.0.0` |
| Release name | `1.0.0` |
| Version name | `1.0.0` |
| Version code | `1` (every later upload needs a higher one, set in `version.properties`) |
| Signing | Play App Signing (Google holds the app signing key; you keep the upload key) |
| Native debug symbols | Not included for now. Play shows a warning about them; it is only a recommendation. Adding them needs the Android NDK version the build tools expect, installed on the build machine |
| R8 mapping file (deobfuscation) | Inside the AAB, read by Play automatically |

### Release notes

The same text is in `distribution/whatsnew/whatsnew-en-US`, and each GitHub release has it as `Dhanika-whats-new.txt`.

```
<en-US>
First release of Dhanika.
• See what's left to spend this month and this week
• Add an expense in a few seconds
• Accounts, budgets, categories and tags
• Repeating payments, with reminders
• Home Screen widgets you design yourself
• App lock with your fingerprint, face or screen lock
• Backups, and CSV import and export
• Optional sync to a Google Sheet you own
No account, no ads, no tracking. Your data stays on your device.
</en-US>
```

## Testing before production

For a personal developer account made after 13 November 2023:

1. **Internal testing** first: up to 100 testers by email, available within minutes, no review wait. Data safety isn't needed for internal-only.
   Link for testers (live since 19 December 2026): https://play.google.com/apps/internaltest/4701428230262788339
   It only works for people on the internal testers' email list, signed in to Play with that address. Others see an error.
2. **Closed testing** with at least **12 testers opted in for 14 days in a row**. A tester who leaves and rejoins starts their 14 days again, so ask a few more than 12.
3. Then **apply for production** in the Dashboard. Google's review usually takes up to 7 days.

## Countries

All countries where Play is available, unless there's a reason to limit it. The app's text is English only so far.

## Before February 2027

Google's new rules from 15 February 2027 look at memory use (Android vitals) and at shrinking the code. Dhanika's release build is already shrunk and obfuscated.

## Publishing from CI/CD

Every `v*` tag builds the signed bundle (`.github/workflows/release.yml`). The job `google-play` then sends it to the **internal testing** track, with the release notes from `distribution/whatsnew`. From there you promote it to closed testing or production in the Play Console, by hand.

- **Version code:** the number of the release run (`-PversionCode=${{ github.run_number }}`), so each upload is higher than the last without editing a file. `version.properties` keeps the version name (`1.0.0`); the tag must match it.
- **Release status:** `draft` by default, so a release waits for you to press **Roll out** in the Play Console. Set the repository variable `PLAY_RELEASE_STATUS` to `completed` to roll out to internal testers at once. Google only accepts `draft` until the app has passed its first review.
- **Without the Play key** the job only warns, and the GitHub release is made as before.

### Set it up once

1. **The first bundle by hand.** Google's API can't create an app. Upload the first `Dhanika-google-play.aab` in the Play Console (Testing → Internal testing → Create new release). Play App Signing is turned on there.
2. **A service account.** In the [Google Cloud console](https://console.cloud.google.com/): choose or create a project, then:
   - APIs & Services → Library → **Google Play Android Developer API** → Enable.
   - IAM & Admin → Service accounts → **Create service account**, named for example `dhanika-release`. It needs no Cloud roles.
   - On the account: Keys → Add key → **JSON**. A file downloads: it is a password, so treat it as one.
3. **Give it rights in Play.** Play Console → Users and permissions → **Invite new users** → the service account's email (`…@….iam.gserviceaccount.com`) → App permissions → Dhanika → tick **Release to testing tracks** (and **Release apps to production** only if CI should ever do that) → Invite. It can take up to a day before Google accepts the key.
4. **Give it to GitHub.** Dhanika-CMP → Settings → Environments → `release` → Add environment secret **`PLAY_SERVICE_ACCOUNT_JSON`**, with the whole JSON file as its value. Then delete the downloaded file.
5. **Release.** Raise `MARKETING_VERSION` in `version.properties` if needed, update `distribution/whatsnew/whatsnew-en-US`, then `git tag v1.0.1 && git push origin v1.0.1`. The release appears in Play Console → Internal testing.

If the job fails with "The caller does not have permission", step 3 isn't active yet, or the app has no bundle uploaded by hand.
