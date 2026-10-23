import { beforeAll, describe, expect, it } from 'vitest';
import { api, createCategory, createCustomer, createRequest, createTechnician, prisma } from './helpers';

const home = { label: 'Home', address: 'Jalan Senopati No. 42, Kebayoran Baru', note: 'Apartment 12B', latitude: -6.2297, longitude: 106.8076 };
const office = { label: 'Office', address: 'Jalan Sudirman Kav. 52, Senayan', latitude: -6.2250, longitude: 106.8000 };

describe('profile photo', () => {
  it('saves an uploaded photo and shows it in /auth/me', async () => {
    const { token } = await createCustomer();
    const res = await api().patch('/auth/me').set('Authorization', token).send({ avatarUrl: '/uploads/1729-123.jpg' });
    expect(res.status).toBe(200);
    expect(res.body.user.avatarUrl).toBe('/uploads/1729-123.jpg');
    expect((await api().get('/auth/me').set('Authorization', token)).body.user.avatarUrl).toBe('/uploads/1729-123.jpg');

    const removed = await api().patch('/auth/me').set('Authorization', token).send({ avatarUrl: null });
    expect(removed.body.user.avatarUrl).toBeNull();
  });

  it('refuses a photo that is not one of our uploads', async () => {
    const { token } = await createCustomer();
    for (const avatarUrl of ['https://tracker.example.com/me.png', '/uploads/../.env', 'javascript:alert(1)']) {
      expect((await api().patch('/auth/me').set('Authorization', token).send({ avatarUrl })).status).toBe(400);
    }
  });

  it("shows the technician's photo in the matches", async () => {
    const category = await createCategory(150_000, 'Washing Machine');
    const tech = await createTechnician([category.id]);
    await prisma.user.update({ where: { id: tech.user.id }, data: { avatarUrl: '/uploads/budi.jpg' } });
    const customer = await createCustomer();
    const request = await createRequest(customer.token, category.id);
    const matches = (await api().get(`/repair-requests/${request.id}/matches`).set('Authorization', customer.token)).body;
    expect(matches[0].avatarUrl).toBe('/uploads/budi.jpg');
  });
});

describe('saved addresses', () => {
  const as = (token: string) => ({
    list: () => api().get('/addresses').set('Authorization', token),
    add: (body: object) => api().post('/addresses').set('Authorization', token).send(body),
    edit: (id: string, body: object) => api().patch(`/addresses/${id}`).set('Authorization', token).send(body),
    remove: (id: string) => api().delete(`/addresses/${id}`).set('Authorization', token),
  });

  it('makes the first address the default, and moves the default on request', async () => {
    const { token } = await createCustomer();
    const first = await as(token).add(home);
    expect(first.status).toBe(201);
    expect(first.body).toMatchObject({ label: 'Home', isDefault: true, note: 'Apartment 12B' });

    const second = await as(token).add(office);
    expect(second.body.isDefault).toBe(false);

    await as(token).edit(second.body.id, { isDefault: true });
    const list = (await as(token).list()).body;
    expect(list.map((a: any) => [a.label, a.isDefault])).toEqual([['Office', true], ['Home', false]]);
  });

  it('hands the default to the oldest address left when the default is deleted', async () => {
    const { token } = await createCustomer();
    const a = (await as(token).add(home)).body;
    await as(token).add(office);
    await as(token).add({ ...office, label: 'Parents' });
    expect((await as(token).remove(a.id)).status).toBe(204);
    const list = (await as(token).list()).body;
    expect(list.filter((x: any) => x.isDefault).map((x: any) => x.label)).toEqual(['Office']);
  });

  it('moves the pin and renames', async () => {
    const { token } = await createCustomer();
    const a = (await as(token).add(home)).body;
    const moved = await as(token).edit(a.id, { label: 'Apartment', latitude: -6.24, longitude: 106.81 });
    expect(moved.body).toMatchObject({ label: 'Apartment', latitude: -6.24, longitude: 106.81, isDefault: true });
    expect((await as(token).edit(a.id, { latitude: -6.25 })).status).toBe(400);
  });

  it("keeps each customer's addresses private and allows at most 10", async () => {
    const owner = await createCustomer();
    const other = await createCustomer();
    const a = (await as(owner.token).add(home)).body;
    expect((await as(other.token).list()).body).toEqual([]);
    expect((await as(other.token).edit(a.id, { label: 'Mine now' })).status).toBe(404);
    expect((await as(other.token).remove(a.id)).status).toBe(404);

    for (let i = 1; i < 10; i++) await as(owner.token).add({ ...office, label: `Place ${i}` });
    expect((await as(owner.token).add({ ...office, label: 'One too many' })).status).toBe(400);

    const tech = await createTechnician([]);
    expect((await as(tech.token).list()).status).toBe(403);
  });
});

describe('matching radius', () => {
  let categoryId: string;
  beforeAll(async () => {
    categoryId = (await createCategory(100_000, 'Water Heater')).id;
    // About 2 km and about 19 km (Depok) from the request in Kebayoran Baru
    await createTechnician([categoryId], { name: 'Near', rating: 4.5, latitude: -6.2400, longitude: 106.8000 });
    await createTechnician([categoryId], { name: 'Far', rating: 4.9, latitude: -6.4025, longitude: 106.7942 });
  });

  it('looks 10 km around the request by default, and up to 25 km when widened', async () => {
    const { token } = await createCustomer();
    const request = await createRequest(token, categoryId, { latitude: -6.2297, longitude: 106.8076 });
    const names = async (query = '') => (await api().get(`/repair-requests/${request.id}/matches${query}`).set('Authorization', token)).body.map((m: any) => m.name);

    expect(await names()).toEqual(['Near']);
    expect(await names('?radiusKm=25')).toEqual(['Far', 'Near']);
    // Never wider than 25 km
    expect(await names('?radiusKm=500')).toEqual(['Far', 'Near']);
  });

  it('tells the app both radii', async () => {
    expect((await api().get('/config')).body).toMatchObject({ matchRadiusKm: 10, widenRadiusKm: 25 });
  });
});
