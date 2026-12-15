# NestWorth Android Wrapper

Android app that wraps the NestWorth web app (`https://nestworth.ducpham.dev`) in a WebView and forwards bank
transaction notifications (VCB, TCB, VIB, UOB — bank apps and bank SMS) to the NestWorth backend.

## How it works

```
Bank app / SMS notification
  → BankNotificationListener   (skips group summaries; reads text, big text, inbox lines, MessagingStyle)
  → BankSources.match          (bank app package, or SMS app + bank sender name)
  → NotificationFilter         (drops OTP / authentication messages only; everything else is sent raw)
  → Room ledger                (unique eventUid → no duplicates from updates or re-posts)
  → SyncNotificationWorker     (POST to webhook; retries 401/403/408/429/5xx/network, max 25 attempts)
  → SweepWorker (hourly)       (re-enqueues PENDING/RETRYING entries whose job was lost)
```

Parsing (amount, currency, card, merchant, time) is done **on the server**: see
[docs/BACKEND_CONTRACT.md](docs/BACKEND_CONTRACT.md). A bank changing its message format then needs a backend
fix, not a new APK.

## Build

Requirements: JDK 17, Android SDK 35.

```bash
./gradlew testDebugUnitTest   # unit tests (filter, bank matching, content extraction, uid, URL allowlist)
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

## First run on a phone

1. Install the APK and open the app; log in to NestWorth (username/password).
2. Grant **Notification access** (the web app calls `openNotificationAccessSettings`).
   - **Android 13+ with a sideloaded APK:** the switch is greyed out ("Restricted setting"). Open
     *App info → ⋮ → Allow restricted settings* first (`openAppDetailsSettings`), then grant access.
3. Exclude the app from battery optimisation (`openBatteryOptimizationSettings`), and on Xiaomi/Oppo/Vivo also
   enable *Autostart*. Otherwise the OEM may kill the listener.
4. The web app calls `configureSync({apiKey})`. Notifications recorded before that are sent at this moment.
5. In each bank app, turn on transaction notifications (biến động số dư / OTT) and make sure the notification
   shows the amount.

### Verify bank package names

Package names in `BankSources.APP_PACKAGES` must match the installed apps (the UOB one is unconfirmed). After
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
- The API key is stored in app-private SharedPreferences. Make keys revocable per device on the backend.
