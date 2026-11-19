import { afterAll, beforeAll, beforeEach, describe, expect, it } from 'vitest';
import { PushService } from '../src/services/push.service';
import { api, createCategory, createCustomer, createRequest, createTechnician, prisma, tomorrow } from './helpers';

const sent: { tokens: string[]; data: Record<string, string> }[] = [];
let dead: string[] = [];

const tokenOf = (name: string) => `${name}-device-token-0123456789`;
const addDevice = (user: { token: string }, token: string) => api().post('/devices').set('Authorization', user.token).send({ token });
/** Everything sent since the last call. */
const pushes = async () => { await PushService.flush(); return sent.splice(0); };
const setOnline = (tech: { token: string }, isAvailable: boolean) =>
  api().patch('/technician/availability').set('Authorization', tech.token).send({ isAvailable });

let categoryId: string;
let rina: Awaited<ReturnType<typeof createCustomer>>;
let budi: Awaited<ReturnType<typeof createTechnician>>;

async function book() {
  const request = await createRequest(rina.token, categoryId);
  const res = await api().post('/bookings').set('Authorization', rina.token)
    .send({ repairRequestId: request.id, technicianId: budi.technician.id, scheduledAt: tomorrow() });
  return res.body;
}

beforeAll(async () => {
  PushService.useSender({ send: async (tokens, data) => { sent.push({ tokens, data }); return tokens.filter(t => dead.includes(t)); } });
  categoryId = (await createCategory(150_000, 'Refrigerator')).id;
  rina = await createCustomer({ name: 'Rina Wijaya' });
  budi = await createTechnician([categoryId], { name: 'Budi Santoso' });
  await addDevice(rina, tokenOf('rina'));
  await addDevice(budi, tokenOf('budi'));
});
beforeEach(async () => { await pushes(); dead = []; });
afterAll(() => PushService.useSender(null));

describe('devices', () => {
  it('moves a phone to whoever logs in on it, and only its owner can remove it', async () => {
    const sari = await createCustomer();
    const andi = await createCustomer();
    const token = tokenOf('shared');

    expect((await addDevice(sari, token)).status).toBe(204);
    await addDevice(andi, token);
    expect(await prisma.deviceToken.findUnique({ where: { token } })).toMatchObject({ userId: andi.user.id });

    await api().delete(`/devices/${token}`).set('Authorization', sari.token);
    expect(await prisma.deviceToken.count({ where: { token } })).toBe(1);
    await api().delete(`/devices/${token}`).set('Authorization', andi.token);
    expect(await prisma.deviceToken.count({ where: { token } })).toBe(0);
  });

  it('needs a login and a real token', async () => {
    expect((await api().post('/devices').send({ token: tokenOf('x') })).status).toBe(401);
    expect((await addDevice(rina, 'short')).status).toBeGreaterThanOrEqual(400);
  });
});

describe('booking updates', () => {
  it('tells the other side, once, with what the app needs to write the text', async () => {
    const booking = await book();
    const booked = await pushes();
    expect(booked).toHaveLength(1); // only the technician: the customer made this booking
    expect(booked[0].tokens).toEqual([tokenOf('budi')]);
    expect(booked[0].data).toMatchObject({ type: 'BOOKED', audience: 'TECHNICIAN', bookingId: booking.id, name: 'Rina Wijaya', categoryName: 'Refrigerator' });

    await api().patch(`/bookings/${booking.id}/accept`).set('Authorization', budi.token);
    const accepted = await pushes();
    expect(accepted).toHaveLength(1);
    expect(accepted[0].tokens).toEqual([tokenOf('rina')]);
    expect(accepted[0].data).toMatchObject({ type: 'ACCEPTED', audience: 'CUSTOMER', name: 'Budi Santoso', requestId: booking.repairRequestId });

    expect(await pushes()).toEqual([]);
  });

  it('keeps old events out of the phone', async () => {
    const booking = await book();
    await pushes();
    const old = await prisma.bookingEvent.create({
      data: { bookingId: booking.id, type: 'ACCEPTED', actorRole: 'TECHNICIAN', createdAt: new Date(Date.now() - 11 * 60 * 1000) },
    });

    expect(await pushes()).toEqual([]);
    expect((await prisma.bookingEvent.findUnique({ where: { id: old.id } }))?.pushedAt).not.toBeNull();
  });

  it('forgets a phone the push service says is gone', async () => {
    const gone = tokenOf('gone');
    await addDevice(budi, gone);
    dead = [gone];

    await book();
    await pushes();

    expect(await prisma.deviceToken.count({ where: { token: gone } })).toBe(0);
    expect(await prisma.deviceToken.count({ where: { token: tokenOf('budi') } })).toBe(1);
  });
});

describe('chat', () => {
  it('sends a short preview to the other person only', async () => {
    const booking = await book();
    await api().patch(`/bookings/${booking.id}/accept`).set('Authorization', budi.token);
    await pushes();

    const res = await api().post(`/bookings/${booking.id}/messages`).set('Authorization', rina.token).send({ content: 'a'.repeat(500) });
    expect(res.status).toBeLessThan(300);

    const chat = await pushes();
    expect(chat).toHaveLength(1);
    expect(chat[0].tokens).toEqual([tokenOf('budi')]);
    expect(chat[0].data).toMatchObject({ type: 'CHAT', audience: 'TECHNICIAN', bookingId: booking.id, name: 'Rina Wijaya' });
    expect(chat[0].data.body).toHaveLength(200);
  });
});

describe('POST /repair-requests/:id/watch', () => {
  const watchTo = (user: { token: string }, id: string) => api().post(`/repair-requests/${id}/watch`).set('Authorization', user.token);

  it("is only for the customer's own open request", async () => {
    const other = await createCustomer();
    const open = await createRequest(rina.token, categoryId);
    expect((await watchTo(other, open.id)).status).toBe(404);

    await api().patch(`/repair-requests/${open.id}/cancel`).set('Authorization', rina.token);
    expect((await watchTo(rina, open.id)).status).toBe(400);
  });

  it('alerts once, when a technician who can take the job comes online', async () => {
    const acCategory = (await createCategory(200_000, 'Air Conditioner')).id;
    const request = await createRequest(rina.token, acCategory);
    expect((await watchTo(rina, request.id)).status).toBe(200);

    const far = await createTechnician([acCategory], { latitude: -7.8, longitude: 110.4 });
    const otherTrade = await createTechnician([categoryId]);
    await setOnline(far, true);
    await setOnline(otherTrade, true);
    expect(await pushes()).toEqual([]);

    const andi = await createTechnician([acCategory], { name: 'Andi Pratama' });
    await setOnline(andi, false);
    await setOnline(andi, true);

    const alerts = await pushes();
    expect(alerts).toHaveLength(1);
    expect(alerts[0].tokens).toEqual([tokenOf('rina')]);
    expect(alerts[0].data).toMatchObject({ type: 'TECHNICIAN_AVAILABLE', requestId: request.id, name: 'Andi Pratama', categoryName: 'Air Conditioner' });

    await setOnline(andi, false);
    await setOnline(andi, true);
    expect(await pushes()).toEqual([]);
  });
});
