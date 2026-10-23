import { beforeAll, describe, expect, it } from 'vitest';
import { api, createAdmin, createCategory, createCustomer, createRequest, createTechnician, prisma, tomorrow } from './helpers';

type Tech = Awaited<ReturnType<typeof createTechnician>>;
type Customer = Awaited<ReturnType<typeof createCustomer>>;

let categoryId: string;
let budi: Tech;

beforeAll(async () => {
  categoryId = (await createCategory(150_000, 'AC')).id;
  // No finished jobs yet, so the "new technician" rule applies: 150.000 − 10% = 135.000
  budi = await createTechnician([categoryId], { name: 'Budi' });
});

/** A customer with a fresh request booked with Budi for tomorrow. */
async function bookBudi(customer?: Customer) {
  const c = customer ?? await createCustomer();
  const request = await createRequest(c.token, categoryId);
  const res = await api().post('/bookings').set('Authorization', c.token)
    .send({ repairRequestId: request.id, technicianId: budi.technician.id, scheduledAt: tomorrow() });
  expect(res.status).toBe(201);
  return { customer: c, request, booking: res.body };
}

const as = (token: string) => ({
  patch: (path: string, body: object = {}) => api().patch(path).set('Authorization', token).send(body),
  post: (path: string, body: object = {}) => api().post(path).set('Authorization', token).send(body),
  get: (path: string) => api().get(path).set('Authorization', token),
});

describe('booking a technician', () => {
  it('charges the price shown in the matches, with no booking fee on top', async () => {
    const c = await createCustomer();
    const request = await createRequest(c.token, categoryId);

    const matches = await as(c.token).get(`/repair-requests/${request.id}/matches`);
    expect(matches.status).toBe(200);
    expect(matches.body[0]).toMatchObject({ id: budi.technician.id, basePrice: 135_000 });
    expect(matches.body[0].pricing.adjustments).toEqual([{ key: 'NEW', percent: -10 }]);

    const res = await as(c.token).post('/bookings', { repairRequestId: request.id, technicianId: budi.technician.id, scheduledAt: tomorrow() });
    expect(res.status).toBe(201);
    expect(res.body).toMatchObject({ status: 'PENDING_ACCEPTANCE', servicePrice: 135_000, totalPrice: 135_000, paymentStatus: 'PENDING' });

    // The request is taken now, so it can't be booked twice
    const again = await as(c.token).post('/bookings', { repairRequestId: request.id, technicianId: budi.technician.id, scheduledAt: tomorrow() });
    expect(again.status).toBe(400);
  });

  it("refuses another customer's request and a time in the past", async () => {
    const owner = await createCustomer();
    const other = await createCustomer();
    const request = await createRequest(owner.token, categoryId);
    const notMine = await as(other.token).post('/bookings', { repairRequestId: request.id, technicianId: budi.technician.id, scheduledAt: tomorrow() });
    expect(notMine.status).toBe(403);
    const past = await as(owner.token).post('/bookings', { repairRequestId: request.id, technicianId: budi.technician.id, scheduledAt: new Date(Date.now() - 60_000).toISOString() });
    expect(past.status).toBe(400);
  });

  it('only lets the booked technician answer', async () => {
    const { booking } = await bookBudi();
    const stranger = await createTechnician([categoryId]);
    expect((await as(stranger.token).patch(`/bookings/${booking.id}/accept`)).status).toBe(403);
    const customer = await createCustomer();
    expect((await as(customer.token).patch(`/bookings/${booking.id}/accept`)).status).toBe(403);
  });
});

describe('time proposals', () => {
  it('allows 3 proposals, then the technician must accept or decline', async () => {
    const { customer, booking, request } = await bookBudi();
    const proposedAt = new Date(Date.now() + 2 * 24 * 60 * 60 * 1000).toISOString();

    for (let n = 1; n <= 3; n++) {
      const propose = await as(budi.token).patch(`/bookings/${booking.id}/propose-time`, { proposedAt });
      expect(propose.status).toBe(200);
      expect(propose.body).toMatchObject({ status: 'RESCHEDULE_PROPOSED', proposalCount: n });
      const reject = await as(customer.token).patch(`/bookings/${booking.id}/reject-proposal`);
      expect(reject.body.status).toBe('PENDING_ACCEPTANCE');
    }
    const fourth = await as(budi.token).patch(`/bookings/${booking.id}/propose-time`, { proposedAt });
    expect(fourth.status).toBe(400);

    const accept = await as(budi.token).patch(`/bookings/${booking.id}/accept`);
    expect(accept.body.status).toBe('SCHEDULED');
    expect((await prisma.repairRequest.findUnique({ where: { id: request.id } }))!.status).toBe('ACCEPTED');
  });

  it('moves the booking to the proposed time when the customer accepts', async () => {
    const { customer, booking } = await bookBudi();
    const proposedAt = new Date(Date.now() + 3 * 24 * 60 * 60 * 1000).toISOString();
    await as(budi.token).patch(`/bookings/${booking.id}/propose-time`, { proposedAt });
    const res = await as(customer.token).patch(`/bookings/${booking.id}/accept-proposal`);
    expect(res.body).toMatchObject({ status: 'SCHEDULED', scheduledAt: proposedAt, proposedAt: null });
  });
});

describe('cancelling and declining', () => {
  it('keeps the reason and reopens the request when the customer cancels', async () => {
    const { customer, booking, request } = await bookBudi();
    const res = await as(customer.token).patch(`/bookings/${booking.id}/cancel`, { reason: 'Found someone closer' });
    expect(res.body).toMatchObject({ status: 'CANCELLED', cancelledBy: 'CUSTOMER', cancelReason: 'Found someone closer' });
    expect((await prisma.repairRequest.findUnique({ where: { id: request.id } }))!.status).toBe('PENDING');
  });

  it('cannot cancel once the technician has accepted', async () => {
    const { customer, booking } = await bookBudi();
    await as(budi.token).patch(`/bookings/${booking.id}/accept`);
    expect((await as(customer.token).patch(`/bookings/${booking.id}/cancel`)).status).toBe(400);
  });

  it("doesn't suggest a technician again after they declined the request", async () => {
    const { customer, booking, request } = await bookBudi();
    await as(budi.token).patch(`/bookings/${booking.id}/decline`);
    const matches = await as(customer.token).get(`/repair-requests/${request.id}/matches`);
    expect(matches.body.map((m: any) => m.id)).not.toContain(budi.technician.id);
  });
});

describe('on the job', () => {
  it('stops at the check fee when the customer declines a required part', async () => {
    const { customer, booking, request } = await bookBudi();
    const id = booking.id;
    await as(budi.token).patch(`/bookings/${id}/accept`);

    // On the way: the live location is shared with this customer only
    const otw = await as(budi.token).patch(`/bookings/${id}/on-the-way`, { latitude: -6.22, longitude: 106.82 });
    expect(otw.body.status).toBe('ON_THE_WAY');
    expect((await as(budi.token).patch(`/bookings/${id}/location`, { latitude: -6.215, longitude: 106.815 })).status).toBe(200);
    const location = await as(customer.token).get(`/bookings/${id}/location`);
    expect(location.body).toMatchObject({ status: 'ON_THE_WAY', latitude: -6.215, longitude: 106.815 });
    const stranger = await createCustomer();
    expect((await as(stranger.token).get(`/bookings/${id}/location`)).status).toBe(403);

    // Starting the job stops sharing the location
    const start = await as(budi.token).patch(`/bookings/${id}/start`);
    expect(start.body).toMatchObject({ status: 'IN_PROGRESS', techLatitude: null });

    // An optional extra: one at a time, and the job can't be finished while it waits
    expect((await as(budi.token).post(`/bookings/${id}/extra-charges`, { item: 'Coolant refill', amount: 80_000, required: false })).status).toBe(201);
    expect((await as(budi.token).post(`/bookings/${id}/extra-charges`, { item: 'Filter', amount: 20_000, required: false })).status).toBe(400);
    expect((await as(budi.token).patch(`/bookings/${id}/complete`)).status).toBe(400);
    let charges = (await as(customer.token).get(`/bookings/${id}`)).body.extraCharges;
    const declinedOptional = await as(customer.token).patch(`/bookings/${id}/extra-charges/${charges[0].id}/decline`);
    expect(declinedOptional.body).toMatchObject({ status: 'IN_PROGRESS', totalPrice: 135_000 });

    // A required part declined: the job stops and the customer pays only the check fee
    await as(budi.token).post(`/bookings/${id}/extra-charges`, { item: 'Compressor', amount: 900_000, required: true });
    charges = (await as(customer.token).get(`/bookings/${id}`)).body.extraCharges;
    const stopped = await as(customer.token).patch(`/bookings/${id}/extra-charges/${charges[1].id}/decline`);
    expect(stopped.body).toMatchObject({ status: 'STOPPED', totalPrice: 50_000 });

    expect((await as(budi.token).patch(`/bookings/${id}/complete`)).status).toBe(400);
    expect((await as(budi.token).patch(`/bookings/${id}/close-check`)).status).toBe(200);
    expect((await as(budi.token).patch(`/bookings/${id}/close-check`)).status).toBe(400);
    expect((await prisma.repairRequest.findUnique({ where: { id: request.id } }))!.status).toBe('COMPLETED');

    const events = (await as(customer.token).get(`/bookings/${id}`)).body.events.map((e: any) => e.type);
    expect(events).toEqual([
      'BOOKED', 'ACCEPTED', 'ON_THE_WAY', 'STARTED',
      'EXTRA_REQUESTED', 'EXTRA_DECLINED', 'EXTRA_REQUESTED', 'EXTRA_DECLINED', 'STOPPED', 'CHECK_CLOSED',
    ]);
  });

  it('adds an approved extra to the total, finishes with a report and takes one review', async () => {
    const { customer, booking } = await bookBudi();
    const id = booking.id;
    await as(budi.token).patch(`/bookings/${id}/accept`);
    // A technician already at the door can start without "on the way"
    expect((await as(budi.token).patch(`/bookings/${id}/start`)).body.status).toBe('IN_PROGRESS');

    expect((await as(customer.token).post(`/bookings/${id}/review`, { rating: 5 })).status).toBe(400);

    await as(budi.token).post(`/bookings/${id}/extra-charges`, { item: 'Coolant refill', amount: 80_000, required: false });
    const charge = (await as(customer.token).get(`/bookings/${id}`)).body.extraCharges[0];
    const approved = await as(customer.token).patch(`/bookings/${id}/extra-charges/${charge.id}/approve`);
    expect(approved.body.totalPrice).toBe(215_000); // 135.000 + 80.000

    const done = await as(budi.token).patch(`/bookings/${id}/complete`, {
      work: ['Cleaned the filter', 'Refilled coolant'],
      note: 'Clean the filter every 3 months',
      photos: [{ url: '/uploads/after.jpg', label: 'AFTER' }],
    });
    expect(done.body).toMatchObject({ status: 'COMPLETED', completionWork: ['Cleaned the filter', 'Refilled coolant'] });
    expect(done.body.photos).toHaveLength(1);

    expect((await as(customer.token).post(`/bookings/${id}/review`, { rating: 4, comment: 'Quick and tidy' })).status).toBe(201);
    expect((await as(customer.token).post(`/bookings/${id}/review`, { rating: 5 })).status).toBe(409);
    const tech = await prisma.technician.findUnique({ where: { id: budi.technician.id } });
    expect(tech).toMatchObject({ rating: 4, totalReviews: 1 });
  });
});

describe('commission', () => {
  it('pays the technician 88% of a job and 92% of a check fee, and counts the rest as revenue once paid', async () => {
    const tech = await createTechnician([categoryId]);
    const customer = await createCustomer();
    const make = async (status: 'COMPLETED' | 'STOPPED', totalPrice: number) => {
      const request = await prisma.repairRequest.create({
        data: { customerId: customer.user.id, categoryId, description: 'Test job for earnings', latitude: -6.2, longitude: 106.8, status: 'COMPLETED' },
      });
      return prisma.booking.create({
        data: {
          repairRequestId: request.id, customerId: customer.user.id, technicianId: tech.technician.id, scheduledAt: new Date(),
          status, servicePrice: totalPrice, totalPrice, paymentStatus: 'PAID', events: { create: { type: status, actorRole: 'TECHNICIAN' } },
        },
      });
    };
    await make('COMPLETED', 150_000);
    await make('STOPPED', 50_000);

    const earnings = (await as(tech.token).get('/technician/earnings')).body;
    expect(earnings.bookings.map((b: any) => [b.checkVisit, b.earned]).sort()).toEqual([[false, 132_000], [true, 46_000]]);
    expect(earnings.total).toBe(178_000);

    const admin = await createAdmin();
    const platform = (await as(admin.token).get('/admin/platform')).body;
    // Only these two bookings are paid in this file's data so far: 12% of 150.000 + 8% of 50.000
    expect(platform.revenueCommission).toBe(22_000);
  });
});

describe('matching', () => {
  it('suggests the 3 best rated approved, online technicians who offer the service', async () => {
    const heater = (await createCategory(100_000, 'Water Heater')).id;
    const ratings = [4.2, 4.9, 3.8, 4.6];
    const techs = await Promise.all(ratings.map(rating => createTechnician([heater], { rating, totalReviews: 3 })));
    const pending = await createTechnician([heater], { rating: 5, approved: false });
    const offline = await createTechnician([heater], { rating: 5 });
    await prisma.technician.update({ where: { id: offline.technician.id }, data: { isAvailable: false } });
    await createTechnician([categoryId], { rating: 5 }); // another service

    const c = await createCustomer();
    const request = await createRequest(c.token, heater);
    const matches = (await as(c.token).get(`/repair-requests/${request.id}/matches`)).body;

    expect(matches.map((m: any) => m.rating)).toEqual([4.9, 4.6, 4.2]);
    const ids = matches.map((m: any) => m.id);
    expect(ids).not.toContain(pending.technician.id);
    expect(ids).not.toContain(offline.technician.id);
    expect(ids).toContain(techs[1].technician.id);
  });
});
