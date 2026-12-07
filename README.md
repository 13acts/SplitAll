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
- Members with colored avatars, managed from a dedicated **Members** screen
- Expenses with **single or multiple payers**
- Split methods: **Equal · Exact amounts · Shares · Percent**
- **Live money previews** under exact, share and percent fields, so you see the
  real amount each person pays while typing
- **Auto-fill**: the last split (and last payer) field is filled automatically
  with the remainder and briefly flashes, so the parts always match the total
- **Swipe-to-reveal** Edit/Delete on expenses; tapping a row expands its paid-by
  and per-person split inline instead of opening the editor
- Per-member balances and **minimal "who pays whom" settlement suggestions**
- **Transfers between members** — record a payment manually or tap **Settled**
  on a suggestion (with Undo), and balances update immediately
- **Summary tab** with an Excel-style table: paid, share, sent, received and net
  per person, plus every expense split and transfer
- **PDF summary export** (built-in Android PDF API, offline) with balances, who
  receives what, per-person splits and payment history
- 20 currencies, locale-aware formatting (works with `12,34` and `12.34` input)
- Categories with icons, date picker, CSV export per group (expenses, balances,
  share matrix, transfers)
- Full JSON backup / restore, including transfers
- Material 3 theming with dynamic color and dark mode
- 100% offline — no permissions, no ads, no tracking

## Tech stack

- Kotlin + Jetpack Compose (Material 3)
- Room database (6 tables: groups, members, expenses, payments, shares, transfers)
- MVVM + Repository, StateFlow, Navigation Compose, manual DI
- Money math in `Long` minor units — never floats
- JUnit tests for the split, settlement, balance, summary and auto-fill engines
  (51 tests)
- PDF export with `android.graphics.pdf.PdfDocument` — no extra dependency

## Project structure

```
app/src/main/java/com/splitall/app/
├── engine/       # Pure money math: parsing, split, balances, summary (JVM-tested)
├── data/         # Room entities, DAOs, repositories, CSV/PDF/JSON export
├── di/           # Manual dependency container
└── ui/           # Compose screens (groups, detail, editors, members, settings)
```

## Building

### Android Studio
Open the project folder, let it sync, press **Run**.

### Command line
```
gradlew.bat assembleDebug
gradlew.bat test
```
APK output: `app/build/outputs/apk/debug/app-debug.apk`

Requirements: JDK 17+, Android SDK platform 35.

## How the money math works

- Every amount is a `Long` in minor units (cents). No floats anywhere.
- Splits use the **largest remainder method**, so the parts always sum exactly
  to the total — a 10.00 € bill split three ways is 3.34 / 3.33 / 3.33, never
  3.33 / 3.33 / 3.33 with a lost cent.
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
