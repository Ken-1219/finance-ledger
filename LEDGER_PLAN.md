# Ledger: Phase 1 analysis and plan

Fork of PennyWise AI (`sarim2000/pennywiseai-tracker`, commit `137b995`, v2.28.0), cloned 2026-12-14.
No source files have been changed yet.

## Licence constraints (must follow)
- **AGPL-3.0**: the fork stays AGPL. Keep the copyright headers and add a "modified by" notice.
- **TRADEMARKS.md**: the app must not be called PennyWise or use its logo or banner. Renaming it to **Ledger** satisfies this.

## What already exists

| Area | Current state | Verdict |
|---|---|---|
| `parser-core` | Pure Kotlin, no Android dependencies. 191 bank parsers (HDFC, SBI, ICICI, Axis, Kotak, IDFC, Yes, Federal, AMEX, OneCard, Slice, PhonePe wallet and more) and 180 test files. Base class `BaseIndianBankParser` plus a `BankParserFactory` registry. | **Keep as is.** This is the core asset. |
| Room DB (`PennyWiseDatabase`, schema v76) | 33 entities. Covers transactions, cards, account balances, merchant mappings, rules and rule applications, refund links, transfer pairing (`transferPairId`), an unrecognized-SMS queue (usable for review) and a duplicate hash (`transactionHash`). | Keep. Extend it as listed below. |
| Categorisation | `RuleEntity`, `MerchantMappingEntity`, `MerchantAliasEntity` and `feature:learnedcategories` | Keep. Check the learn-on-edit flow. |
| SMS ingestion | `SmsBroadcastReceiver` plus the `worker/smsscan` pipeline, including an OTP classifier | Keep |
| Backup | JSON backup encrypted with AES-GCM and PBKDF2 (`BackupCrypto`), CSV export through opencsv, folder backup with a Keystore-held passphrase | Keep. Check that it works. |
| App lock | Biometric lock, `DeviceSecretBox` (Keystore) | Keep |
| Flavors | `fdroid` (Pro features unlocked, no Play libraries) and `standard` (Play Billing, in-app update and in-app review) | **Build on `fdroid` and delete `standard`.** |

## Remove (network and unwanted features)

| Item | Where | Why |
|---|---|---|
| On-device AI chat, Qwen model download, voice input | `litertlm`, `Constants.ModelDownload` (r2.dev), chat UI, `RECORD_AUDIO` | Downloads a 1.5 GB model and needs microphone and network permissions |
| AI access relay / MCP | `aiaccess/*` (`ai.pennywise.zynth.dev`), `FOREGROUND_SERVICE_CONNECTED_DEVICE` | Sends data off the device |
| Licence and billing | `billing/*`, `LicenseClient` (dodopayments), Play Billing, in-app update and in-app review | Paywall |
| Webhooks | `data/webhook/*` and its four entities | Sends transactions to external URLs |
| Exchange rates | `feature:exchangerates`, `open.er-api.com` | Network call; the app tracks INR only |
| Web parser link, share card URL, Discord and GitHub links | `Constants.WEB_PARSER_URL`, `ShareCardExporter` | External links |
| Other modules | `iosApp`, `pennywise-web`, `relay`, `crowdin`, `fastlane`, `baselineprofile` | Not needed for a personal Android build |
| Ktor client and OkHttp | app dependencies | Unused once the items above are gone |
| **`INTERNET` permission** | Manifest | Removing it lets the OS enforce that the app cannot use the network, which is stronger proof than code review. |

Decided 2026-12-14:
- **Keep** `READ_CONTACTS` (opt-in contact names for UPI IDs) and goals, loans and trips.
- **Remove** `BankNotificationListenerService` and all 11 widgets (Glance dependency included).

## Gaps against the spec

1. **The database is not encrypted.** It uses Room with the system SQLite driver. Plan: add SQLCipher (`net.zetetic:sqlcipher-android`) with a random key wrapped by the Android Keystore, and a one-time migration that encrypts the existing plaintext database. Room/driver compatibility needs checking first.
2. **The full SMS body is stored** (`smsBody`, used in 44 files). Plan: keep it for debugging and review, but it becomes protected once the database is encrypted. Add an optional setting to clear it after a successful parse.
3. **Transaction status** (pending, failed, reversed) has no column. Failed and declined messages are currently filtered out during scanning. Add a column.
4. **Payment method** (UPI, IMPS, NEFT, card, ATM) is not stored as a column. Add a column filled by the parser.
5. **Credit card bill payment as a settlement.** Parsers recognise bill payments but treatment is inconsistent. Must verify the money is never counted as an expense twice.
6. **Flags for manually entered and manually edited** transactions: check whether they exist and add them if missing.
7. Spec categories versus the existing default categories: reconcile the two lists.
8. Logging: 27 files call `Log.d/i/v`. Strip these in release builds with ProGuard `-assumenosideeffects`, and check that none of them logs SMS content.

## Environment
- Android SDK installed with Homebrew `android-commandlinetools` at `/opt/homebrew/share/android-commandlinetools`. Installed packages: platforms 36 and 37.1, build-tools 36, platform-tools. `local.properties` points to it.
- No device connected over `adb` yet. On the phone, turn on USB debugging under Developer options.

## Phase plan (from the spec, adjusted for what exists)
2. **Fork**: rebrand to Ledger with application ID `com.ledger.app` (the source namespace stays `com.pennywiseai.*` to keep diffs small), remove the `standard` flavor, build `fdroidDebug`, install, and smoke test.
3. **Privacy**: make the removals above, remove `INTERNET`, add SQLCipher, add ProGuard log stripping, audit with `aapt dump permissions` and the merged manifest, and test with network traffic blocked.
4. **Engine**: add status, payment-method and manual-edit columns (Room migration plus backup defaults, following AGENTS.md rule 3), audit settlement handling, and add tests with synthetic SMS samples.
5–7. **Categories, ledger and analytics**: mostly existing. Close the gaps against the spec and set up the five-tab navigation.
8. **Release**: signed release APK (local keystore) and install on the phone.

## Development log
- 2026-12-15, Phases 4–8:
  - Engine:
    - `CardBillPayment.settle`: credit card bill payments become TRANSFERs. The bank side is "from" and the card side is "to", so they are never counted as an expense or income. Audited over the 712-message parity corpus: exactly 3 rows change, all card payments.
    - `OwnTransferMatcher`: a debit and credit pair between own accounts becomes a TRANSFER automatically, but only on evidence (an SMS names the other account's last digits after an account marker). Matching amount and time alone stays a suggestion the user confirms.
    - `PaymentMethod`: UPI, credit or debit card, IMPS, NEFT, RTGS, net banking, ATM, cash, cheque or wallet, derived from the SMS. Ledger rows show the method and the account, and the ledger can filter by method.
  - UI (unslop, "passbook" direction):
    - One graphite light/dark theme with a ledger-green accent; semantic colour only for money in and out.
    - Standard motion; no blur; headings at Medium weight; no Bold, ExtraBold or Black.
    - Circles in place of blob shapes, initials in place of cartoon avatars.
    - Labelled five-tab bar (Home, Ledger, Analytics, Accounts, Settings).
    - Home header shows "Ledger" over the month; the month's income, expenses and saved figures are open by default.
    - No support or Pro rows; Conscience quips are off; onboarding and FAQ copy no longer claim AI.
  - Release: signed v2 with a local RSA-4096 key (password in the git-ignored `local.properties`). The APK is 15.6 MB, down from 80 MB. Verified with `aapt2`: no INTERNET or storage permissions. Runs on the emulator (Android 16) and is installed on the phone with 0 INTERNET grants.
  - Tests: parser-core 2,637 and app 3,334 unit tests pass.
  - Not done yet / known limits:
    - Transaction status (pending, failed) is not stored; failed or declined SMS are filtered out, as before.
    - There is no "manually edited" flag.
    - Webhook and chat tables still exist in the schema.
    - The owl mascot still appears in a few places.
    - Encrypted backup and CSV export exist and are unit-tested, but were not round-tripped on a device.
    - Debug builds still say "Ledger Debug".
- 2026-12-14/15, Phase 3 (privacy hardening):
  - Removed: AI chat tab, LiteRT-LM on-device model and its downloader (r2.dev), the AI-access relay (ai.pennywise.zynth.dev) with its foreground service and Quick Settings tile, webhooks, licence checks (dodopayments), purchase and upgrade flows, tip-jar nudges, the bank-app notification listener, all 11 Glance widgets, the GitHub, Discord and Play Store links, the user guide link, and SMS "report to developer". The report feature put a bank SMS's full text into a pennywise.zynth.dev URL opened in the browser.
  - Exchange rates: online fetch (open.er-api.com) removed; manual rates only.
  - Dependencies removed: Ktor (core, okhttp, content negotiation, mock), LiteRT-LM, Glance, AndroidX sqlite-framework. Added: `net.zetetic:sqlcipher-android:4.20.0`.
  - Permissions removed: INTERNET and ACCESS_NETWORK_STATE (also stripped from library manifests via `tools:node="remove"`), FOREGROUND_SERVICE_CONNECTED_DEVICE, CHANGE_NETWORK_STATE, and the notification-listener service.
  - Remaining permissions: READ_SMS and RECEIVE_SMS (detection), POST_NOTIFICATIONS, VIBRATE, USE_BIOMETRIC (app lock), READ_CONTACTS (opt-in UPI names), RECORD_AUDIO (voice quick add), plus WAKE_LOCK, RECEIVE_BOOT_COMPLETED and FOREGROUND_SERVICE from WorkManager. The debug build alone adds READ/WRITE_EXTERNAL_STORAGE from LeakCanary.
  - Database: SQLCipher through `SQLCipherDriver` (Room 3). A random 256-bit key is sealed by an Android Keystore AES-GCM key in `noBackupFilesDir`. A plaintext database from an earlier build is encrypted in place, and the original is replaced only after the copy opens with the key.
  - Logs: release R8 rules strip `Log.d/v/i/w/e`.
  - Verified on the phone over Wi-Fi adb (physical device):
    - `aapt2 dump permissions` lists no INTERNET, and `dumpsys package` shows 0 INTERNET grants.
    - The plaintext database from the previous build migrated. Its header is now random, the app starts without a crash, and a pulled copy reports "file is not a database" in sqlite3. The first migration attempt crashed because ATTACH lacked CREATE_IF_NECESSARY; the plaintext was left intact, which confirmed the safeguard works.
  - Deliberate stubs (`ponytail:`), to be removed in the redesign: `EntitlementGate` is constantly true, and `UpgradeSheet`, `SupportDevelopmentDialog` and `WidgetRefresher` are no-ops so their callers still compile.
  - Open:
    - The webhook and chat tables are still in the schema; a drop migration is planned.
    - The owl mascot and the "Conscience" quips go in the redesign.
    - Release signing is not set up yet.
- 2026-12-14, Phase 2 (fork and rebrand):
  - Application ID set to `io.github.ken1219.ledger` (debug builds append `.debug`) and the version reset to 0.1.0 (code 1). The Kotlin namespace stays `com.pennywiseai.tracker` to keep diffs small.
  - Build flavors collapsed into one build. The F-Droid sources moved into `main` (with `IS_FDROID_BUILD = true` kept so existing code compiles). The `standard` flavor was deleted together with Play Billing, In-App Update and In-App Review. ABI splits were removed; the build is arm64-only.
  - The `baselineprofile` module and `benchmarkSeed` were removed (performance tooling only).
  - 14 translations were dropped; the app is English only.
  - User-visible "PennyWise" strings changed to "Ledger", backup files are named `Ledger_Backup*`, and the share card says "LEDGER". The backup format IDs (`PWENC`, `.pennywisebackup`) are kept for compatibility.
  - New icon: an adaptive vector ledger-page mark on green (#14532D), with a monochrome layer, plus an in-app logo and a notification icon. The PennyWise mipmaps, owl notification icon, share-card logo, `banner.png` and `screenshots/` were removed.
  - Verified: `./gradlew :app:assembleDebug` passes and produces a 78 MB APK.
  - Open: the PennyWise owl mascot is still drawn in code (`ui/components/mascot`, about 45 files). It goes in Phase 3 (chat removal) and the redesign.
- 2026-12-14: Cloned the repo and completed the Phase 1 analysis. No code changes.
