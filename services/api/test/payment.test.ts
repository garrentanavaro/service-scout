import { beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { createSnapTransaction, getStatus } from '../src/utils/midtrans';
import { api, createCategory, createCustomer, createTechnician, prisma } from './helpers';
import { midtrans } from './midtrans';

vi.mock('../src/utils/midtrans', async importOriginal => ({
  ...await importOriginal<typeof import('../src/utils/midtrans')>(),
  createSnapTransaction: vi.fn(),
  getStatus: vi.fn(),
}));

let categoryId: string;
let tech: Awaited<ReturnType<typeof createTechnician>>;

beforeAll(async () => {
  categoryId = (await createCategory(150_000, 'Washing Machine')).id;
  tech = await createTechnician([categoryId]);
});
beforeEach(() => midtrans.reset());

/** A booking in [status] (finished jobs are paid), written straight to the database. */
async function bookingIn(status: 'SCHEDULED' | 'COMPLETED' | 'STOPPED', totalPrice = 157_500) {
  const customer = await createCustomer();
  const request = await prisma.repairRequest.create({
    data: { customerId: customer.user.id, categoryId, description: 'Drum does not spin', latitude: -6.2, longitude: 106.8, status: 'COMPLETED' },
  });
  const booking = await prisma.booking.create({
    data: {
      repairRequestId: request.id, customerId: customer.user.id, technicianId: tech.technician.id,
      scheduledAt: new Date(), status, servicePrice: 150_000, totalPrice, paymentStatus: 'PENDING',
    },
  });
  return { customer, booking };
}

const pay = (token: string, bookingId: string) => api().post(`/bookings/${bookingId}/pay`).set('Authorization', token);
const notify = (body: object) => api().post('/payments/midtrans/notification').send(body);
const paidEvents = (bookingId: string) => prisma.bookingEvent.count({ where: { bookingId, type: 'PAID' } });

describe('starting a payment', () => {
  it('waits until the job is done', async () => {
    const { customer, booking } = await bookingIn('SCHEDULED');
    expect((await pay(customer.token, booking.id)).status).toBe(400);
    expect(createSnapTransaction).not.toHaveBeenCalled();
  });

  it("opens a Midtrans page for the booking's total and reuses it", async () => {
    const { customer, booking } = await bookingIn('COMPLETED');
    const first = await pay(customer.token, booking.id);
    expect(first.status).toBe(200);
    expect(first.body.redirectUrl).toContain('midtrans.com');
    expect(vi.mocked(createSnapTransaction).mock.calls[0][0]).toMatchObject({ amount: 157_500 });

    const second = await pay(customer.token, booking.id);
    expect(second.body.orderId).toBe(first.body.orderId);
    expect(createSnapTransaction).toHaveBeenCalledTimes(1);
  });

  it('charges only the check fee for a stopped job', async () => {
    const { customer, booking } = await bookingIn('STOPPED', 52_500);
    await pay(customer.token, booking.id);
    expect(vi.mocked(createSnapTransaction).mock.calls[0][0]).toMatchObject({ amount: 52_500 });
  });

  it("is only for the booking's own customer", async () => {
    const { booking } = await bookingIn('COMPLETED');
    const other = await createCustomer();
    expect((await pay(other.token, booking.id)).status).toBe(403);
    expect((await pay(tech.token, booking.id)).status).toBe(403);
  });
});

describe('Midtrans notification', () => {
  it('rejects a body with a wrong signature', async () => {
    const { customer, booking } = await bookingIn('COMPLETED');
    const { orderId } = (await pay(customer.token, booking.id)).body;
    midtrans.status = 'settlement';
    const forged = { ...midtrans.notification(orderId, '157500.00'), signature_key: 'f'.repeat(128) };
    expect((await notify(forged)).status).toBe(403);
    expect((await prisma.booking.findUnique({ where: { id: booking.id } }))!.paymentStatus).toBe('PENDING');
  });

  it('trusts what Midtrans reports, not what the body says', async () => {
    const { customer, booking } = await bookingIn('COMPLETED');
    const { orderId } = (await pay(customer.token, booking.id)).body;
    // Signed, but Midtrans itself still says pending
    expect((await notify(midtrans.notification(orderId, '157500.00', { transaction_status: 'settlement' }))).status).toBe(200);
    expect(getStatus).toHaveBeenCalledWith(orderId);
    expect((await prisma.booking.findUnique({ where: { id: booking.id } }))!.paymentStatus).toBe('PENDING');
  });

  it('marks the booking paid once, even when webhooks and refreshes arrive together', async () => {
    const { customer, booking } = await bookingIn('COMPLETED');
    const { orderId } = (await pay(customer.token, booking.id)).body;
    midtrans.status = 'settlement';

    const body = midtrans.notification(orderId, '157500.00');
    const results = await Promise.all([
      notify(body), notify(body),
      api().post(`/bookings/${booking.id}/pay/refresh`).set('Authorization', customer.token),
    ]);
    expect(results.map(r => r.status)).toEqual([200, 200, 200]);

    const paid = await prisma.booking.findUnique({ where: { id: booking.id }, include: { payment: true } });
    expect(paid).toMatchObject({ paymentStatus: 'PAID', payment: { status: 'PAID', method: 'QRIS' } });
    expect(await paidEvents(booking.id)).toBe(1);

    expect((await pay(customer.token, booking.id)).status).toBe(409);
  });

  it('lets the customer try again with a new page after an expired one', async () => {
    const { customer, booking } = await bookingIn('COMPLETED');
    const first = (await pay(customer.token, booking.id)).body.orderId;
    midtrans.status = 'expire';
    await notify(midtrans.notification(first, '157500.00'));
    expect((await prisma.payment.findUnique({ where: { bookingId: booking.id } }))!.status).toBe('FAILED');

    midtrans.status = 'pending';
    const second = (await pay(customer.token, booking.id)).body.orderId;
    expect(second).not.toBe(first);
    expect(createSnapTransaction).toHaveBeenCalledTimes(2);
  });

  it("answers OK for an order that isn't ours (a dashboard test)", async () => {
    expect((await notify(midtrans.notification('SS-unknown-1', '10000.00'))).status).toBe(200);
  });
});
