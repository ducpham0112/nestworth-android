# Native bridge (web app ↔ Android)

Available only on `https://nestworth.ducpham.dev`, main frame, inside the Android app
(user agent contains `NestWorthAndroid/<version>`). `window.NativeBridge` is undefined everywhere else, and on
very old WebViews without WebMessageListener support.

## Helper

```js
const nativeCall = (() => {
  const bridge = window.NativeBridge;
  if (!bridge) return null;
  let seq = 0;
  const pending = new Map();
  bridge.onmessage = (e) => {
    const res = JSON.parse(e.data);
    const p = pending.get(res.id);
    if (!p) return;
    pending.delete(res.id);
    res.ok ? p.resolve(res.result) : p.reject(new Error(res.error));
  };
  return (method, params = {}) => new Promise((resolve, reject) => {
    const id = ++seq;
    pending.set(id, { resolve, reject });
    bridge.postMessage(JSON.stringify({ id, method, params }));
  });
})();

// if (nativeCall) { const s = await nativeCall('getStatus'); }
```

## Methods

| Method | Params | Result |
|---|---|---|
| `getStatus` | – | `{notificationAccessGranted, batteryUnrestricted, notificationsEnabled, loggedIn, webhookUrl, ledgerCounts:{PENDING,RETRYING,SYNCED,FAILED}, appVersion, sdkInt}` |
| `openNotificationAccessSettings` | – | `true` |
| `openAppDetailsSettings` | – | `true` (for "Allow restricted settings" on Android 13+) |
| `openBatteryOptimizationSettings` | – | `true` |
| `configureSync` | `{webhookUrl?}` | number of entries queued for upload (optional: uploads start by themselves once logged in). Errors if the URL is not allowlisted |
| `clearSync` | – | `true` (resets the webhook URL to the default) |
| `getLedger` | `{limit?: 1..200}` | array of ledger rows |
| `retryUnsynced` | – | number of PENDING/RETRYING/FAILED entries queued again |
| `getSeenPackages` | – | array of package names that posted notifications |
| `getUpdateStatus` | – | `{enabled, versionCode, versionName, lastCheckAt}` (`enabled` is false on debug builds) |
| `checkForUpdate` | – | `{versionCode, versionName, size, notes, mandatory}` when newer, else `null` |
| `installUpdate` | – | `true` if an update was found (the app then shows its own confirm/progress UI) |
| `getPushStatus` | – | push status (below) |
| `enablePush` | `{userId}` | push status. Shows the Android 13+ notification prompt if needed, so give it no timeout |
| `disablePush` | – | push status. Turns push off at once, also offline |

## Push status

`{supported, reason, permission, enabled, userId, token}`

| Field | Value |
|---|---|
| `supported` | `false` when the phone or the build cannot receive push |
| `reason` | `null`, `"noConfig"` (APK built without Firebase) or `"noPlayServices"` |
| `permission` | `"granted"`, `"prompt"` (Android can still ask) or `"blocked"` (turn on in app settings: `openAppDetailsSettings`) |
| `enabled` | the stored switch of this phone |
| `userId` | who `enablePush` was called for, else `null` |
| `token` | FCM token; only when `supported`, `enabled` and `granted`, else `null` |

A refused permission or an unsupported phone is a status, not an error. `enablePush` fails with `"tokenFailed"`
when Firebase gives no token; apps without these methods answer `"Unknown method"`.

The server sends FCM data messages `{body, url?}`. The app shows them only while push is on and the user is logged
in; tapping opens `url` when it is a `/#go=...` path, otherwise the app home.

Re-check `getStatus` on `visibilitychange` to notice when the user returns from Settings.
