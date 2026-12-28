import { randomUUID } from 'node:crypto';

const ALLOWED_DEST_TYPES = new Set(['SEPA_BANK', 'PAYPAL', 'STRIPE_CONNECT', 'SWIFT_INTERNATIONAL']);

const ALLOWED_TRANSITIONS = {
  SCHEDULED: new Set(['PROCESSING', 'CANCELLED']),
  PROCESSING: new Set(['PAID', 'FAILED']),
  FAILED: new Set(['SCHEDULED', 'CANCELLED']),
  PAID: new Set(),
  CANCELLED: new Set(),
};

function assertPositiveCents(amountCents, field = 'amountCents') {
  if (!Number.isInteger(amountCents) || amountCents <= 0) {
    const err = new Error(`${field} must be a positive integer (minor units / cents)`);
    err.status = 400;
    throw err;
  }
}

export class PayoutLedger {
  constructor() {
    /** @type {Array<{id:string,type:string,label:string,account:string,bic:string,currency:string,createdAt:string}>} */
    this.destinations = [];
    /** @type {Array<{id:string,amountCents:number,currency:string,source:string,reference:string,createdAt:string}>} */
    this.funding = [];
    /** @type {Array<{id:string,destinationId:string,amountCents:number,currency:string,status:string,reference:string,notes:string,createdAt:string,updatedAt:string,completedAt:string|null}>} */
    this.payouts = [];
  }

  getBalance(currency = 'EUR') {
    const fundedCents = this.funding
      .filter((f) => f.currency === currency)
      .reduce((sum, f) => sum + f.amountCents, 0);

    const reservedCents = this.payouts
      .filter((p) => p.currency === currency && (p.status === 'SCHEDULED' || p.status === 'PROCESSING'))
      .reduce((sum, p) => sum + p.amountCents, 0);

    const paidOutCents = this.payouts
      .filter((p) => p.currency === currency && p.status === 'PAID')
      .reduce((sum, p) => sum + p.amountCents, 0);

    return {
      currency,
      fundedCents,
      reservedCents,
      paidOutCents,
      availableCents: fundedCents - reservedCents - paidOutCents,
    };
  }

  addDestination({ type, label, account, bic = '', currency = 'EUR' }) {
    if (!ALLOWED_DEST_TYPES.has(type)) {
      const err = new Error(`Unsupported destination type: ${type}`);
      err.status = 400;
      throw err;
    }
    if (!account || typeof account !== 'string' || !account.trim()) {
      const err = new Error('Destination account (IBAN, PayPal email, or Stripe account ID) is required');
      err.status = 400;
      throw err;
    }
    const destination = {
      id: `DST-${randomUUID().slice(0, 8).toUpperCase()}`,
      type,
      label: (label || type).trim(),
      account: account.trim(),
      bic: (bic || '').trim(),
      currency: (currency || 'EUR').toUpperCase(),
      createdAt: new Date().toISOString(),
    };
    this.destinations.push(destination);
    return destination;
  }

  recordFunding({ amountCents, currency = 'EUR', source = 'MANUAL_DEPOSIT', reference = '' }) {
    assertPositiveCents(amountCents);
    const entry = {
      id: `FND-${randomUUID().slice(0, 8).toUpperCase()}`,
      amountCents,
      currency: (currency || 'EUR').toUpperCase(),
      source: (source || 'MANUAL_DEPOSIT').trim(),
      reference: reference || `REF-${randomUUID().slice(0, 8).toUpperCase()}`,
      createdAt: new Date().toISOString(),
    };
    this.funding.push(entry);
    return entry;
  }

  requestPayout({ destinationId, amountCents, currency = 'EUR', notes = '' }) {
    assertPositiveCents(amountCents);
    const dest = this.destinations.find((d) => d.id === destinationId);
    if (!dest) {
      const err = new Error(`Payout destination not found: ${destinationId}`);
      err.status = 404;
      throw err;
    }
    const cur = (currency || 'EUR').toUpperCase();
    const { availableCents } = this.getBalance(cur);
    if (amountCents > availableCents) {
      const err = new Error(`Insufficient available balance: available ${availableCents} cents, requested ${amountCents} cents`);
      err.status = 409;
      throw err;
    }
    const now = new Date().toISOString();
    const payout = {
      id: `POUT-${randomUUID().slice(0, 8).toUpperCase()}`,
      destinationId: dest.id,
      amountCents,
      currency: cur,
      status: 'SCHEDULED',
      reference: `PAYOUT-${randomUUID().slice(0, 8).toUpperCase()}`,
      notes: (notes || '').trim(),
      createdAt: now,
      updatedAt: now,
      completedAt: null,
    };
    this.payouts.push(payout);
    return payout;
  }

  transitionPayout(payoutId, nextStatus, notes = '') {
    const payout = this.payouts.find((p) => p.id === payoutId);
    if (!payout) {
      const err = new Error(`Payout not found: ${payoutId}`);
      err.status = 404;
      throw err;
    }
    const allowed = ALLOWED_TRANSITIONS[payout.status] || new Set();
    if (!allowed.has(nextStatus)) {
      const err = new Error(`Invalid payout state transition: ${payout.status} -> ${nextStatus}`);
      err.status = 409;
      throw err;
    }
    payout.status = nextStatus;
    payout.updatedAt = new Date().toISOString();
    if (notes) payout.notes = notes.trim();
    if (nextStatus === 'PAID') {
      payout.completedAt = payout.updatedAt;
    } else if (nextStatus === 'SCHEDULED') {
      payout.completedAt = null;
    }
    return payout;
  }
}
