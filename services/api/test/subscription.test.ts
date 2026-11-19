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

  it('marks the plan with the most active subscribers as most popular', async () => {
    const customer = await createCustomer();
    const res = await api().get('/plans').set('Authorization', customer.token);
    expect(res.body.find((p: any) => p.id === planId)).toMatchObject({ popular: true });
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

describe('plan visits: new times and chat', () => {
  const DAY = 24 * 60 * 60 * 1000;
  const inDays = (days: number) => new Date(Date.now() + days * DAY).toISOString();
  let tech: Awaited<ReturnType<typeof createTechnician>>;

  beforeAll(async () => {
    // Only this technician qualifies, so every plan below goes to them
    await prisma.technician.updateMany({ data: { rating: 0 } });
    tech = await createTechnician([acId], { rating: 4.9, totalReviews: 50, ...home });
  });

  const reschedule = (token: string, visitId: string, scheduledAt: string) =>
    api().patch(`/subscriptions/visits/${visitId}/reschedule`).set('Authorization', token).send({ scheduledAt });
  const answer = (visitId: string, verb: 'accept' | 'decline') =>
    api().patch(`/technician/plan-visits/${visitId}/reschedule/${verb}`).set('Authorization', tech.token);
  const firstVisit = (sub: { visits: { number: number; id: string; scheduledAt: Date }[] }) => [...sub.visits].sort((a, b) => a.number - b.number)[0];

  it('waits for the technician to accept a new time, then moves the visit', async () => {
    const customer = await createCustomer();
    const sub = await subscribeAndPay(customer);
    expect(sub.technicianId).toBe(tech.technician.id);
    const visit = firstVisit(sub);
    const asked = inDays(10);

    const res = await reschedule(customer.token, visit.id, asked);
    expect(res.status).toBe(200);
    const pending = res.body.subscription.visits.find((v: any) => v.id === visit.id);
    expect(pending).toMatchObject({ proposedAt: asked, scheduledAt: visit.scheduledAt.toISOString() });

    // The technician is told, and sees the new time on the visit
    const techNotes = (await api().get('/notifications').set('Authorization', tech.token)).body;
    expect(techNotes[0]).toMatchObject({ type: 'PLAN_RESCHEDULE_REQUESTED', visitId: visit.id, visitNumber: 1, categoryName: 'Home' });

    const accepted = await answer(visit.id, 'accept');
    expect(accepted.body).toMatchObject({ scheduledAt: asked, proposedAt: null });
    const customerNotes = (await api().get('/notifications').set('Authorization', customer.token)).body;
    expect(customerNotes[0]).toMatchObject({ type: 'PLAN_RESCHEDULE_ACCEPTED', subscriptionId: sub.id });
  });

  it('keeps the original time when the technician declines', async () => {
    const customer = await createCustomer();
    const sub = await subscribeAndPay(customer);
    const visit = firstVisit(sub);
    await reschedule(customer.token, visit.id, inDays(12));
    const declined = await answer(visit.id, 'decline');
    expect(declined.body).toMatchObject({ scheduledAt: visit.scheduledAt.toISOString(), proposedAt: null });
    expect((await answer(visit.id, 'accept')).status).toBe(400); // nothing left to answer
  });

  it('refuses a time too soon, past the next visit, or on someone else\'s plan', async () => {
    const customer = await createCustomer();
    const sub = await subscribeAndPay(customer);
    const visit = firstVisit(sub);
    expect((await reschedule(customer.token, visit.id, new Date(Date.now() + 2 * 60 * 60 * 1000).toISOString())).status).toBe(400);
    expect((await reschedule(customer.token, visit.id, inDays(200))).status).toBe(400);
    const other = await createCustomer();
    expect((await reschedule(other.token, visit.id, inDays(10))).status).toBe(404);
  });

  it('moves the visit straight away when the plan has no technician yet', async () => {
    await prisma.technician.update({ where: { id: tech.technician.id }, data: { rating: 0 } });
    try {
      const customer = await createCustomer();
      const sub = await subscribeAndPay(customer);
      expect(sub.technicianId).toBeNull();
      const visit = firstVisit(sub);
      const when = inDays(9);
      const res = await reschedule(customer.token, visit.id, when);
      expect(res.body.subscription.visits.find((v: any) => v.id === visit.id)).toMatchObject({ scheduledAt: when, proposedAt: null });
    } finally {
      await prisma.technician.update({ where: { id: tech.technician.id }, data: { rating: 4.9 } });
    }
  });

  it('lets only the plan\'s customer and technician chat, once a technician is assigned', async () => {
    const customer = await createCustomer();
    const sub = await subscribeAndPay(customer);
    const thread = `/subscriptions/${sub.id}/messages`;

    expect((await api().post(thread).set('Authorization', customer.token).send({ content: 'Can you come in the morning?' })).status).toBe(201);
    expect((await api().post(thread).set('Authorization', tech.token).send({ content: 'Sure, 9 am works.' })).status).toBe(201);
    const list = (await api().get(thread).set('Authorization', customer.token)).body;
    expect(list.canSend).toBe(true);
    expect(list.messages.map((m: any) => [m.content, m.mine])).toEqual([['Can you come in the morning?', true], ['Sure, 9 am works.', false]]);

    const stranger = await createCustomer();
    expect((await api().get(thread).set('Authorization', stranger.token)).status).toBe(403);
  });
});
