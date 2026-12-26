# NestWorth Android Wrapper

Android app that wraps the NestWorth web app (`https://nestworth.ducpham.dev`) in a WebView and forwards bank
transaction notifications (23 banks and the TCBS broker app in `BankSources.APP_PACKAGES`, SMS from VCB, TCB, VIB and UOB, and Techcombank on Zalo) to the NestWorth backend.

## How it works

```
Bank app / SMS notification
  → BankNotificationListener   (skips group summaries; reads text, big text, inbox lines, MessagingStyle)
  → BankSources.match          (bank app package, SMS app + bank sender name, or Zalo + exact name)
  → NotificationFilter         (drops OTP / authentication messages only; everything else is sent raw)
  → Room ledger                (unique eventUid → no duplicates from updates or re-posts)
  → NotificationSnapshot       (every readable field + all extras, as JSON)
  → SyncNotificationWorker     (POST /api/v1/android/notifications with the web session cookie;
                                retries 401/403/408/429/5xx/network, max 25 attempts)
  → SweepWorker (hourly)       (re-enqueues PENDING/RETRYING entries whose job was lost)
```

The backend stores each raw notification and parses it **on the server** (amount, currency, card, merchant,
time); so far only the Techcombank app has a parser, other banks stay in the review queue: see
[docs/BACKEND_CONTRACT.md](docs/BACKEND_CONTRACT.md). A bank changing its message format then needs a backend
fix, not a new APK.

## Build

Requirements: JDK 17, Android SDK 35.

```bash
./gradlew testDebugUnitTest   # unit tests (filter, bank matching, content extraction, uid, URL allowlist)
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

## CI (GitHub Actions)

`.github/workflows/android.yml` runs on every push, PR and `v*` tag:

- unit tests, lint, debug APK (`nestworth-debug-<run>` artifact; package `dev.ducpham.nestworth.debug`)
- release APK (`nestworth-release-<run>` artifact), signed when the secrets below exist
- `versionCode` = workflow run number, `versionName` = `1.4.<run>`
- on `main` (and `v*` tags), when signed: a GitHub Release with the APK and `latest.json`, which the app's
  self-updater picks up through the backend

Repository secrets (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `NESTWORTH_KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `NESTWORTH_KEYSTORE_PASSWORD` | keystore password |
| `NESTWORTH_KEY_ALIAS` | key alias |
| `NESTWORTH_KEY_PASSWORD` | key password |

Optional secret `NESTWORTH_GOOGLE_SERVICES_BASE64`: `base64 -i google-services.json` of a Firebase project with
the Android apps `dev.ducpham.nestworth` and `dev.ducpham.nestworth.debug`. Without it the APKs build and run,
only push is unavailable. For a local build with push, put the file at `app/google-services.json` (never commit it).

Create the keystore once and keep a backup: **an app signed with a different key can never update the
installed one** (you would have to uninstall and lose the local ledger).

```bash
keytool -genkeypair -v -keystore release.jks -alias nestworth -keyalg RSA -keysize 4096 -validity 10000
```

## Self-update

Release builds check `GET https://nestworth.ducpham.dev/api/v1/android/latest` on start (at most every 6 hours).
When a newer `versionCode` exists the app asks, downloads the APK from the NestWorth host, checks SHA-256 and
the signing certificate, then installs it with PackageInstaller.

- First update: Android asks once to allow *Install unknown apps* for NestWorth, then shows its install prompt.
- Android 12+: once NestWorth itself has installed an update, later updates install without a prompt.
- After installing, Android closes the app; open it again.
- If the update is not installed (blocked, cancelled, or no answer from the system), the app says why and offers a retry.
- **Samsung Auto Blocker** blocks updates of apps installed outside Galaxy Store/Google Play. Turn it off in *Settings →
  Security and privacy → Auto Blocker*, update, then turn it back on.
- The web app can also call `getUpdateStatus`, `checkForUpdate`, `installUpdate` (see docs/WEB_BRIDGE.md).
- Backend endpoints (repo `so-chi-tieu`): see docs/BACKEND_CONTRACT.md → *App self-update endpoints*. They
  require the user to be logged in to the web app.

## First run on a phone

1. Install the **release** APK (from the GitHub Release or the CI artifact) and open the app; log in to NestWorth (username/password).
2. Grant **Notification access** (the web app calls `openNotificationAccessSettings`).
   - **Android 13+ with a sideloaded APK:** the switch is greyed out ("Restricted setting"). Open
     *App info → ⋮ → Allow restricted settings* first (`openAppDetailsSettings`), then grant access.
3. Exclude the app from battery optimisation (`openBatteryOptimizationSettings`), and on Xiaomi/Oppo/Vivo also
   enable *Autostart*. Otherwise the OEM may kill the listener.
   The app itself also checks notification access, battery restrictions and permission to post notifications.
   While one is missing it reminds you at most once every 2 days (a setup guide in the app with a button to each settings screen, or a system notification
   that opens it).
   *Autostart* cannot be checked, so it is never part of the reminder.
4. Stay logged in to NestWorth in the app: uploads use the web session cookie. Notifications recorded while
   logged out are sent after the next page load once logged in.
5. Optional push notifications: in the app, open *Cài đặt → Kênh nhận → Push* and turn it on (Android 13+ asks
   for the notification permission). Needs Google Play Services. On Xiaomi/Oppo/Vivo enable *Autostart*, or
   messages may not arrive while the app is closed.
6. In each bank app, turn on transaction notifications (biến động số dư / OTT) and make sure the notification
   shows the amount.

### Verify bank package names

Package names in `BankSources.APP_PACKAGES` must match the installed apps. After
the listener has run for a while, `getSeenPackages` lists every package that posted a notification (names only,
no content). Or: `adb shell dumpsys notification --noredact | grep pkg=`.

## Security

- The web page reaches native code only through `WebViewCompat.addWebMessageListener`, restricted to origin
  `https://nestworth.ducpham.dev` and to the main frame. There is no `addJavascriptInterface`.
  See [docs/WEB_BRIDGE.md](docs/WEB_BRIDGE.md).
- The webhook URL can only point at an allowlisted host (`AppConfig.isAllowedWebhookUrl`), so even a script
  running on the page cannot redirect bank notifications elsewhere.
- Navigation to anything other than the exact app host opens outside the WebView.
- No cleartext traffic, no file access in the WebView, no backup of DB/prefs, OTP messages never leave the phone.
- Uploads are authenticated with the web session cookie (7-day session); there is no separate API key.
