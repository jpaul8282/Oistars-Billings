# Oistars Billings — Payout & Funding Backend

Minimal zero-dependency Node.js (`>=20`) service implementing:

- **Integer-cents ledger** (no floating-point drift).
- **Explicit payout destinations** (`SEPA_BANK`, `PAYPAL`, `STRIPE_CONNECT`, `SWIFT_INTERNATIONAL`) with no hardcoded accounts.
- **Funding-backed balance enforcement** — payouts are rejected with `409 Conflict` when requested funds exceed `availableCents`.
- **Strict payout state machine** — `SCHEDULED -> PROCESSING -> PAID | FAILED`, `FAILED -> SCHEDULED | CANCELLED`. Silent `FAILED -> PAID` transitions are rejected.

## Run

```bash
cd server
npm test   # runs node --test
npm start  # listens on 0.0.0.0:8080 (override with HOST / PORT)
```

## Endpoints

- `GET /health`
- `GET /api/balance?currency=EUR`
- `GET /api/destinations`
- `POST /api/destinations` `{ type, label, account, bic?, currency? }`
- `POST /api/funding` `{ amountCents, currency?, source?, reference? }`
- `GET /api/payouts`
- `POST /api/payouts` `{ destinationId, amountCents, currency?, notes? }`
- `POST /api/payouts/:id/transition` `{ status, notes? }`
