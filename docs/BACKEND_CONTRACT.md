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
