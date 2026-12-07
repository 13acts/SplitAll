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
- Members with colored avatars
- Expenses with **single or multiple payers**
- Split methods: **Equal · Exact amounts · Shares · Percent**
- Per-member balances and **minimal "who pays whom" settlement suggestions**
- 20 currencies, locale-aware formatting (works with `12,34` and `12.34` input)
- Categories with icons, date picker, CSV export per group
- Full JSON backup / restore
- Material 3 theming with dynamic color and dark mode
- 100% offline — no permissions, no ads, no tracking

## Tech stack

- Kotlin + Jetpack Compose (Material 3)
- Room database (5 tables: groups, members, expenses, payments, shares)
- MVVM + Repository, StateFlow, Navigation Compose, manual DI
- Money math in `Long` minor units — never floats
- JUnit tests for the split and settlement engines (22 tests)

## Project structure

```
app/src/main/java/com/splitall/app/
├── engine/       # Pure money math: parsing, split, settlement (JVM-tested)
├── data/         # Room entities, DAOs, repositories, prefs
├── di/           # Manual dependency container
└── ui/           # Compose screens (groups, group detail, editors, settings)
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

## Notes

- The OneDrive folder syncs build artifacts too — if builds feel slow or files
  lock, mark this folder "Always keep on this device", or exclude `build/`
  and `.gradle/` from sync.
- All user-visible strings live in `res/values/strings.xml`, ready for
  French (or any other) localization.

## License

No license file yet — all rights reserved by default. Add one before
redistributing.
