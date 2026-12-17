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

Re-check `getStatus` on `visibilitychange` to notice when the user returns from Settings.
