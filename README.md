# SplitAll

> **Vibe coded.** This entire app — code, UI, tests, and this README — was built
> in a single session by an AI coding agent ([OpenCode](https://opencode.ai))
> working from a plain-language request. No human wrote the Kotlin. It builds,
> it runs, and its test suite passes, but treat it as a vibes-first project:
> read the code before you trust it with money.

A bill splitting app for Android — like Splid, but with **unlimited groups**,
no account, and no cloud. Everything stays on your device.

## Why another bill splitter?

Splid caps you at a couple of groups on the free tier. SplitAll doesn't cap
anything: create as many groups as you want — trips, flatmates, dinners,
festivals, the office coffee fund — for free, forever, offline.

## Features

- **Unlimited groups** — trips, flatmates, dinners, events, no limits
- Members with colored avatars, managed from the group editor
- Expenses with **single or multiple payers**
- Split methods: **Equal · Exact amounts · Shares · Percent**
- **Fair cent rounding across expenses**: for splits such as 5 € ÷ 3, the
  rounded shares are remembered and the extra cents rotate between members
  instead of always going to the same person
- **Live money previews** under exact, share and percent fields, so you see the
  real amount each person pays while typing
- **Auto-fill**: the last split (and last payer) field is filled automatically
  with the remainder and briefly flashes, so the parts always match the total
- **Swipe-to-reveal** Edit/Delete on expenses; tapping a row expands its paid-by
  and per-person split inline instead of opening the editor
- Per-member balances and **minimal "who pays whom" settlement suggestions**
- **Balances and settle-up in one tab**: net positions with proportional bars,
  suggested transfers with a **Settled** button, manual transfers and history
- **Transfers between members** — record a payment manually or tap **Settled**
  on a suggestion (with Undo), and balances update immediately
- **Summary tab** with a Splid-style ledger matrix: every expense and transfer
  on its own row (newest first), with paid (green) and owed (red) amounts per
  member, separated member columns, a bold net footer, and a **total
  expenditure** table showing each member's own share and percentage
- **Amount calculator**: the amount field opens a custom bottom-sheet keypad
  (digits, `,`, `+ − × ÷`, parentheses, backspace, clear) with a live result
  preview — no system keyboard needed
- **Time of day on expenses** — new expenses default to the current time, the
  time can be cleared to keep an entry date-only, and transfers stay date-only
- **PDF summary export** (built-in Android PDF API, offline) as an A4 landscape
  matrix matching the Summary tab, plus total expenditure and suggested payments
- 20 currencies, locale-aware formatting (works with `12,34` and `12.34` input)
- Categories with icons, date picker, CSV export per group (expenses with time,
  balances, share matrix, transfers)
- Full JSON backup / restore, including transfers and expense times
- Material 3 theming with dynamic color and dark mode
- 100% offline — no permissions, no ads, no tracking

## Tech stack

- Kotlin + Jetpack Compose (Material 3)
- Room database (6 tables: groups, members, expenses, payments, shares, transfers)
- MVVM + Repository, StateFlow, Navigation Compose, manual DI
- Money math in `Long` minor units — never floats
- JUnit tests for the split, settlement, balance, summary, auto-fill and amount
  expression engines, including fair rounding (77 tests)
- PDF export with `android.graphics.pdf.PdfDocument` — no extra dependency

## Project structure

```
app/src/main/java/com/splitall/app/
├── engine/       # Pure money math: parsing, split, balances, summary (JVM-tested)
├── data/         # Room entities, DAOs, repositories, CSV/PDF/JSON export
├── di/           # Manual dependency container
└── ui/           # Compose screens (groups, detail, editors, settings)
```

## Building

### Requirements

- JDK 17 or newer (Android Studio bundles one; JDK 21 works too)
- Android SDK **Platform 35** + Build-Tools
- The SDK location, via one of:
  - `local.properties` in the repo root with `sdk.dir`, e.g.
    `sdk.dir=C:\\Users\\<you>\\AppData\\Local\\Android\\Sdk`
  - or the `ANDROID_HOME` environment variable
  - Android Studio writes `local.properties` on first sync; the file is
    gitignored, so each clone needs its own

### Android Studio

Open the project folder, let it sync, press **Run** — the zero-setup path.

### Command line

From the repo root (`gradlew.bat` on Windows, `./gradlew` on macOS/Linux):

```
gradlew.bat assembleDebug   # builds the debug APK
gradlew.bat installDebug    # installs it on a connected device/emulator
gradlew.bat test            # runs the 77 JVM unit tests
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

## Release APK

Release APKs must be signed with your own keystore. The Gradle path below is
the shortest from a terminal; Android Studio can do it too (see below).

### 1. Bump the version

Edit `app/build.gradle.kts`: increment `versionCode` and set `versionName`
(e.g. `1.1.0`). Android refuses to update over an APK with the same
`versionCode`.

### 2. Create a keystore (once)

From the repo root, with the JDK's `keytool`:

```
keytool -genkeypair -v -keystore splitall-release.jks -alias splitall -keyalg RSA -keysize 2048 -validity 10000
```

Keep the keystore and both passwords backed up and private: every future update
must be signed with the **same** key, or Android rejects the install.
`*.jks` / `*.keystore` are already gitignored, so the keystore stays out of git.

### 3. Tell Gradle about it

Create `keystore.properties` in the repo root (gitignored too):

```
storeFile=splitall-release.jks
storePassword=yourStorePassword
keyAlias=splitall
keyPassword=yourKeyPassword
```

### 4. Build

```
gradlew.bat assembleRelease
```

Signed APK: `app/build/outputs/apk/release/app-release.apk` — ready to install
or share. `gradlew.bat installRelease` installs it on a connected device.

Without `keystore.properties` the build still succeeds, but the result is
`app-release-unsigned.apk`, which Android refuses to install. Signing is what
turns it into a releasable APK.

### Alternative: Android Studio

**Build → Generate Signed App Bundle / APK → APK**, pick or create the keystore,
select the **release** variant. Output: `app/release/app-release.apk`.

### Play Store

Upload an app bundle instead of an APK:

```
gradlew.bat bundleRelease   # app/build/outputs/bundle/release/app-release.aab
```

## How the money math works

- Every amount is a `Long` in minor units (cents). No floats anywhere.
- Splits use the **largest remainder method**, so the parts always sum exactly
  to the total — a 10.00 € bill split three ways is 3.34 / 3.33 / 3.33, never
  3.33 / 3.33 / 3.33 with a lost cent. Equal splits remember the rounded result
  and rotate the extra cents on subsequent expenses, so repeated uneven bills
  do not always charge the first members the larger share.
- Settlement uses a greedy **minimum cash flow** pass: biggest debtor pays
  biggest creditor, repeat. You get at most *n − 1* transfers for *n* members.
- Transfers are **not expenses**: a payment from A to B moves money between
  balances (`A += amount`, `B -= amount`) without changing the group's total
  spending. "Settled" simply records such a transfer, so every debt can be
  traced back and undone.

## Notes

- The OneDrive folder syncs build artifacts too — if builds feel slow or files
  lock, mark this folder "Always keep on this device", or exclude `build/`
  and `.gradle/` from sync.
- All user-visible strings live in `res/values/strings.xml`, ready for
  French (or any other) localization.

## License

No license file yet — all rights reserved by default. Add one before
redistributing.
