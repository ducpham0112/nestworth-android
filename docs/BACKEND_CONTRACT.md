# NestWorth Backend — Mobile Notification Webhook Contract (v2)

## Endpoint: `POST /api/webhooks/mobile-notification`

Headers:
- `Authorization: Bearer <API_KEY>` — one key per device, revocable, tied to the user account.
- `Idempotency-Key: <eventUid>`

Body:
```json
{
  "source": "ANDROID_NOTIFICATION",
  "eventUid": "sha256 hex",
  "bank": "VCB | TCB | VIB | UOB",
  "channel": "APP | SMS",
  "packageName": "com.VCB",
  "title": "Biến động số dư",
  "text": "raw notification text, unparsed",
  "hasAmount": true,
  "postedAt": "2026-12-15T07:02:11.123Z",
  "appVersion": "1.4.0"
}
```

`hasAmount` is only a hint. The device forwards **every** non-OTP notification from a bank source, including
promotions and system notices: classification is the backend's job.

## Responses (the device's retry behaviour depends on them)

| Case | Status | Device |
|---|---|---|
| Stored (new or duplicate `eventUid`) | `200` | SYNCED |
| Stored but could not be parsed / not a transaction | `200` (`{"parsed": false}`) | SYNCED |
| Bad or revoked key | `401` / `403` | retries with backoff (up to 25 attempts) |
| Rate limited / server error | `429` / `5xx` | retries |
| Malformed body | `400` / `422` | FAILED; only a manual retry resends it |

Never return 4xx for text that is valid but unparseable: store it raw and handle it later.

## Processing

1. **Store raw first.** `UNIQUE(user_id, eventUid)`; on conflict return 200.
2. **Parse asynchronously**, one parser per `bank` × `channel`, versioned, so stored raw rows can be re-parsed after
   a parser fix. Extract: direction (+/−), amount, currency, original amount/currency for FX card transactions,
   card/account last 4, merchant/description, balance, bank reference, **transaction time from the text**
   (Asia/Ho_Chi_Minh), falling back to `postedAt`.
   Outcomes: `TRANSACTION`, `NOT_TRANSACTION` (promo, notice), `UNPARSED` (needs a parser fix).
3. **Cross-source merge** (`ANDROID_NOTIFICATION` ↔ `GMAIL_REALTIME` ↔ `STATEMENT_PDF`):
   - Candidate key: `(user, bank, account/card last4 when known, direction)`.
   - Amount: match on the original amount + currency when present (a USD card spend appears as USD in the
     notification and as converted VND on the statement); otherwise allow a small tolerance for
     authorisation vs settlement (hotels, fuel, tips).
   - Time window: ±10 min against Gmail; 0 to +7 days against statement posting date (international
     transactions post late).
   - Several candidates (two identical coffees): pick the closest in time; each existing transaction can absorb
     **at most one** record per source. Two `ANDROID_NOTIFICATION` records are never merged with each other.
   - On match: enrich missing fields (merchant, exact time, reference) and append the source; do not insert a
     new row. Reversals and refunds are separate transactions linked to the original, not merges.

---

# App self-update endpoints

Implemented in the backend repo `ducpham0112/so-chi-tieu` (`apps/api/src/android-release.ts`, setup in
`apps/api/ANDROID_UPDATE.md`). The GitHub repo is private, so the app never talks to GitHub. The backend holds a
fine-grained GitHub token (**Contents: read-only** on `ducpham0112/nestworth-android`, env
`ANDROID_RELEASE_TOKEN`) and serves the latest release.

CI publishes one GitHub Release per signed build of `main`, tagged `android-v1.4.<run>`, with two assets:
- `nestworth-1.4.<run>.apk` (release-signed)
- `latest.json`:
  ```json
  {"versionCode": 42, "versionName": "1.4.42", "sha256": "<hex>", "size": 1054288,
   "notes": "commit message", "mandatory": false, "apkAsset": "nestworth-1.4.42.apk", "commit": "<sha>"}
  ```

Both endpoints require the logged-in web session (cookie `sid`, sent by the app from the WebView cookie
store); otherwise `401`.

## `GET /api/v1/android/latest`

1. `GET https://api.github.com/repos/ducpham0112/nestworth-android/releases/latest` (cache ~5 min).
2. Download its `latest.json` asset (`GET /repos/{o}/{r}/releases/assets/{id}` with
   `Accept: application/octet-stream`).
3. Respond `200`:
   ```json
   {"versionCode": 42, "versionName": "1.4.42", "sha256": "<hex>", "size": 1054288, "notes": "...",
    "mandatory": false, "apkUrl": "https://nestworth.ducpham.dev/api/v1/android/apk/42"}
   ```
   `apkUrl` **must** be on `nestworth.ducpham.dev` (the app refuses any other host). Set `mandatory: true` to
   force an update (no "Later" button). Not configured or no release yet → `404`; GitHub unreachable → `502`
   (the app ignores both on automatic checks).

## `GET /api/v1/android/apk/{versionCode}`

Find the release whose `latest.json` has that `versionCode`, then stream the APK asset
(`Accept: application/octet-stream`, follow the redirect) with `Content-Type:
application/vnd.android.package-archive` and `Content-Length`. Do not redirect the client to GitHub's signed
URL: the app only downloads from the NestWorth host. The app verifies `sha256` and the signing certificate
before installing.
