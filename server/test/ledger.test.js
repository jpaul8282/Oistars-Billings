import test from 'node:test';
import assert from 'node:assert/strict';
import { PayoutLedger } from '../src/ledger.js';

test('rejects payout when available balance is insufficient', () => {
  const ledger = new PayoutLedger();
  const dest = ledger.addDestination({
    type: 'PAYPAL',
    label: 'Merchant PayPal',
    account: 'payouts@example.com',
  });
  ledger.recordFunding({ amountCents: 10000, currency: 'EUR' });

  assert.throws(
    () => ledger.requestPayout({ destinationId: dest.id, amountCents: 15000, currency: 'EUR' }),
    /Insufficient available balance/
  );
  assert.equal(ledger.payouts.length, 0);
  assert.equal(ledger.getBalance('EUR').availableCents, 10000);
});

test('reserves balance on scheduled payout and blocks FAILED -> PAID transition', () => {
  const ledger = new PayoutLedger();
  const dest = ledger.addDestination({
    type: 'SEPA_BANK',
    label: 'Primary SEPA',
    account: 'NL00BANK0123456789',
    bic: 'BANKNL2A',
  });
  ledger.recordFunding({ amountCents: 50000, currency: 'EUR' });

  const payout = ledger.requestPayout({ destinationId: dest.id, amountCents: 20000, currency: 'EUR' });
  assert.equal(payout.status, 'SCHEDULED');
  assert.equal(ledger.getBalance('EUR').availableCents, 30000);

  ledger.transitionPayout(payout.id, 'PROCESSING');
  ledger.transitionPayout(payout.id, 'FAILED', 'Gateway timeout');

  // Failed payouts must NOT jump straight to PAID.
  assert.throws(
    () => ledger.transitionPayout(payout.id, 'PAID'),
    /Invalid payout state transition: FAILED -> PAID/
  );

  // Explicit re-queue to SCHEDULED is allowed.
  const requeued = ledger.transitionPayout(payout.id, 'SCHEDULED', 'Re-queued after review');
  assert.equal(requeued.status, 'SCHEDULED');
  assert.equal(requeued.completedAt, null);
});

test('allows full SCHEDULED -> PROCESSING -> PAID settlement and updates balance', () => {
  const ledger = new PayoutLedger();
  const dest = ledger.addDestination({
    type: 'STRIPE_CONNECT',
    label: 'Stripe Express',
    account: 'acct_test_123',
  });
  ledger.recordFunding({ amountCents: 25000, currency: 'EUR' });

  const payout = ledger.requestPayout({ destinationId: dest.id, amountCents: 10000, currency: 'EUR' });
  ledger.transitionPayout(payout.id, 'PROCESSING');
  const paid = ledger.transitionPayout(payout.id, 'PAID', 'Settled by provider');

  assert.equal(paid.status, 'PAID');
  assert.ok(paid.completedAt);
  const balance = ledger.getBalance('EUR');
  assert.equal(balance.fundedCents, 25000);
  assert.equal(balance.paidOutCents, 10000);
  assert.equal(balance.reservedCents, 0);
  assert.equal(balance.availableCents, 15000);
});
