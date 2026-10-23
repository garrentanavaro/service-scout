import { describe, expect, it } from 'vitest';
import { PricingSettings } from '@prisma/client';
import { PricingService } from '../src/services/pricing.service';
import { api, createAdmin, createCustomer } from './helpers';

// The defaults in the schema (and on AD9 until an admin changes them)
const settings: PricingSettings = {
  id: 1, certifiedPct: 15, topRatedPct: 10, topRatedMinRating: 4.8, topRatedMinReviews: 20,
  newTechPct: -10, newTechMaxJobs: 5, maxTotalPct: 25, updatedAt: new Date(),
};
const regular = { isCertified: false, rating: 4.5, totalReviews: 10, completedJobs: 12 };
const price = (base: number, tech: Partial<typeof regular>, s = settings) => PricingService.priceFor(base, { ...regular, ...tech }, s);

describe('technician price', () => {
  it('is the standard price when no rule applies', () => {
    expect(price(150_000, {})).toMatchObject({ finalPrice: 150_000, adjustments: [], totalPercent: 0 });
  });

  it('adds 15% for a certified technician, rounded to Rp 1.000', () => {
    expect(price(130_000, { isCertified: true }).finalPrice).toBe(150_000); // 149.500 → 150.000
  });

  it('adds 10% for top rated only with enough reviews', () => {
    expect(price(100_000, { rating: 4.8, totalReviews: 20 }).finalPrice).toBe(110_000);
    expect(price(100_000, { rating: 4.9, totalReviews: 19 }).finalPrice).toBe(100_000);
    expect(price(100_000, { rating: 4.7, totalReviews: 50 }).finalPrice).toBe(100_000);
  });

  it('takes 10% off for a new technician', () => {
    expect(price(150_000, { completedJobs: 4 }).finalPrice).toBe(135_000);
    expect(price(150_000, { completedJobs: 5 }).finalPrice).toBe(150_000);
  });

  it('adds the rules together', () => {
    const p = price(100_000, { isCertified: true, rating: 5, totalReviews: 30 });
    expect(p.adjustments.map(a => a.key)).toEqual(['CERTIFIED', 'TOP_RATED']);
    expect(p).toMatchObject({ totalPercent: 25, finalPrice: 125_000 });
    expect(price(100_000, { isCertified: true, completedJobs: 0 }).finalPrice).toBe(105_000);
  });

  it('caps the increase at the maximum', () => {
    const generous = { ...settings, certifiedPct: 20, topRatedPct: 15 };
    expect(price(100_000, { isCertified: true, rating: 5, totalReviews: 30 }, generous)).toMatchObject({ totalPercent: 25, finalPrice: 125_000 });
  });

  it('skips a rule an admin set to 0%', () => {
    expect(price(100_000, { isCertified: true }, { ...settings, certifiedPct: 0 }).adjustments).toEqual([]);
  });
});

describe('app config', () => {
  it('serves the fee, check fee and limits the app shows', async () => {
    const res = await api().get('/config');
    expect(res.status).toBe(200);
    expect(res.body).toMatchObject({ commissionRate: 0.12, checkCommissionRate: 0.08, checkFee: 50_000, maxTimeProposals: 3, planMinRating: 4.7 });
    expect(res.body.defaultLocation).toEqual({ latitude: -6.2088, longitude: 106.8456, label: 'Jakarta' });
  });

  it('only lists the support contacts that are set', async () => {
    const before = { ...process.env };
    try {
      process.env.SUPPORT_WHATSAPP = '+62 812-3456-7890';
      delete process.env.SUPPORT_EMAIL;
      expect((await api().get('/config')).body.support).toEqual({ whatsapp: '6281234567890', email: null });
    } finally {
      process.env = before;
    }
  });
});

describe('pricing rules (AD9)', () => {
  it('only lets an admin change them', async () => {
    const admin = await createAdmin();
    const customer = await createCustomer();
    const list = await api().get('/admin/pricing').set('Authorization', admin.token);
    expect(list.status).toBe(200);
    expect((await api().get('/admin/pricing').set('Authorization', customer.token)).status).toBe(403);
  });
});
