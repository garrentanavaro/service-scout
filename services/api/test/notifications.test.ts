import { beforeAll, describe, expect, it } from 'vitest';
import { api, createAdmin, createCategory, createCustomer, createRequest, createTechnician, tomorrow } from './helpers';

let categoryId: string;
let budi: Awaited<ReturnType<typeof createTechnician>>;
let rina: Awaited<ReturnType<typeof createCustomer>>;
let sari: Awaited<ReturnType<typeof createCustomer>>;

async function book(customer: typeof rina) {
  const request = await createRequest(customer.token, categoryId);
  const res = await api().post('/bookings').set('Authorization', customer.token)
    .send({ repairRequestId: request.id, technicianId: budi.technician.id, scheduledAt: tomorrow() });
  return res.body;
}
const list = (token: string) => api().get('/notifications').set('Authorization', token);

beforeAll(async () => {
  categoryId = (await createCategory(150_000, 'Refrigerator')).id;
  budi = await createTechnician([categoryId], { name: 'Budi Santoso' });
  rina = await createCustomer({ name: 'Rina Wijaya' });
  sari = await createCustomer({ name: 'Sari Lestari' });

  // Rina books, Budi accepts and is on his way. Sari books and is still waiting.
  const rinas = await book(rina);
  await api().patch(`/bookings/${rinas.id}/accept`).set('Authorization', budi.token);
  await api().patch(`/bookings/${rinas.id}/on-the-way`).set('Authorization', budi.token).send({});
  await book(sari);
});

describe('GET /notifications', () => {
  it("shows a customer only what the technician did on their own bookings, newest first", async () => {
    const res = await list(rina.token);
    expect(res.status).toBe(200);
    expect(res.body.map((n: any) => n.type)).toEqual(['ON_THE_WAY', 'ACCEPTED']); // not their own BOOKED
    expect(res.body[0]).toMatchObject({ name: 'Budi Santoso', categoryName: 'Refrigerator', actorRole: 'TECHNICIAN' });

    expect((await list(sari.token)).body).toEqual([]);
  });

  it('shows a technician what customers did, with the customer as the other person', async () => {
    const res = await list(budi.token);
    expect(res.body.map((n: any) => [n.type, n.name])).toEqual([['BOOKED', 'Sari Lestari'], ['BOOKED', 'Rina Wijaya']]);
  });

  it('needs a customer or technician login', async () => {
    expect((await api().get('/notifications')).status).toBe(401);
    const admin = await createAdmin();
    expect((await list(admin.token)).status).toBe(403);
  });
});
