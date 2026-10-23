import { beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { api, createCategory, createCustomer, createTechnician, prisma } from './helpers';
import { midtrans } from './midtrans';

vi.mock('../src/utils/midtrans', async importOriginal => ({
  ...await importOriginal<typeof import('../src/utils/midtrans')>(),
  createSnapTransaction: vi.fn(),
  getStatus: vi.fn(),
}));

let acId: string;
let planId: string;

beforeAll(async () => {
  acId = (await createCategory(150_000, 'AC')).id;
  planId = (await prisma.subscriptionPlan.create({
    data: { name: 'Home', price: 600_000, period: 'YEAR', visits: 4, maxUnits: 3, categoryIds: [acId] },
  })).id;
});
beforeEach(() => midtrans.reset());

const inAWeek = () => new Date(Date.now() + 7 * 24 * 60 * 60 * 1000).toISOString();
const home = { latitude: -6.2, longitude: 106.8 };

/** Subscribes [customer] to the Home plan and has Midtrans confirm the payment. */
async function subscribeAndPay(customer: Awaited<ReturnType<typeof createCustomer>>) {
  const start = await api().post('/subscriptions').set('Authorization', customer.token)
    .send({ planId, units: [{ name: 'Bedroom AC', categoryId: acId }], address: 'Jl. Senopati No. 42', ...home, firstVisitAt: inAWeek() });
  expect(start.status).toBe(200);
  midtrans.status = 'settlement';
  expect((await api().post('/payments/midtrans/notification').send(midtrans.notification(start.body.orderId, '600000.00'))).status).toBe(200);
  return prisma.customerSubscription.findUniqueOrThrow({ where: { id: start.body.subscriptionId }, include: { visits: true } });
}

describe('maintenance plans', () => {
  it('activates after payment, lays out the visits and picks a technician rated 4.7 or higher', async () => {
    // The closest technician is rated too low, so the plan goes to the next one
    await createTechnician([acId], { rating: 4.6, totalReviews: 30, ...home });
    const topRated = await createTechnician([acId], { rating: 4.8, totalReviews: 30, latitude: -6.3, longitude: 106.9 });

    const sub = await subscribeAndPay(await createCustomer());
    expect(sub).toMatchObject({ status: 'ACTIVE', method: 'QRIS', technicianId: topRated.technician.id });
    expect(sub.visits).toHaveLength(4);
    // Rp 600.000 / 4 visits, minus the 12% commission
    expect(sub.visits.every(v => v.payout === 132_000)).toBe(true);
  });

  it('refuses a unit the plan does not cover and a second active plan', async () => {
    const customer = await createCustomer();
    const fridge = await createCategory(130_000, 'Refrigerator');
    const notCovered = await api().post('/subscriptions').set('Authorization', customer.token)
      .send({ planId, units: [{ name: 'Kitchen fridge', categoryId: fridge.id }], address: 'Jl. Senopati No. 42', firstVisitAt: inAWeek() });
    expect(notCovered.status).toBe(400);

    await subscribeAndPay(customer);
    const second = await api().post('/subscriptions').set('Authorization', customer.token)
      .send({ planId, units: [{ name: 'Bedroom AC', categoryId: acId }], address: 'Jl. Senopati No. 42', firstVisitAt: inAWeek() });
    expect(second.status).toBe(409);
  });

  it('lets only a technician rated 4.7 or higher take a plan nobody serves, first come first served', async () => {
    await prisma.technician.updateMany({ data: { rating: 0 } }); // nobody qualifies when it is paid
    const sub = await subscribeAndPay(await createCustomer());
    expect(sub.technicianId).toBeNull();

    const low = await createTechnician([acId], { rating: 4.5, totalReviews: 10 });
    const first = await createTechnician([acId], { rating: 4.9, totalReviews: 40 });
    const second = await createTechnician([acId], { rating: 4.7, totalReviews: 40 });
    const take = (token: string) => api().post(`/technician/plans/${sub.id}/take`).set('Authorization', token);

    expect((await take(low.token)).status).toBe(403);
    expect((await take(first.token)).status).toBe(200);
    expect((await take(second.token)).status).toBe(409);
  });
});
