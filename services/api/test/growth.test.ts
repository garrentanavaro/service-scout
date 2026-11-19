import { describe, expect, it } from 'vitest';
import { api, createCategory, createCustomer, createTechnician, prisma } from './helpers';

const upload = (tech: { token: string }, type: string) =>
  api().put(`/technician/documents/${type}`).set('Authorization', tech.token).send({ url: `/uploads/${type.toLowerCase()}.jpg` });
const submit = (tech: { token: string }) => api().post('/technician/documents/submit').set('Authorization', tech.token);

describe('T8 documents', () => {
  it('takes the two new types and submits only when the three required ones are in', async () => {
    const tech = await createTechnician([], { approved: false });
    expect((await upload(tech, 'ID_CARD')).status).toBe(200);
    expect((await upload(tech, 'SELFIE')).status).toBe(200);
    expect((await upload(tech, 'PORTFOLIO')).status).toBe(200);
    expect((await submit(tech)).status).toBe(400); // no tools photo yet

    expect((await upload(tech, 'TOOLS')).status).toBe(200);
    const res = await submit(tech);
    expect(res.status).toBe(200);
    expect(res.body.documentsSubmittedAt).toBeTruthy();
    expect((await prisma.technician.findUnique({ where: { id: tech.technician.id } }))?.documentsSubmittedAt).not.toBeNull();
  });

  it('waits for a photo the admin asked to retake', async () => {
    const tech = await createTechnician([], { approved: false });
    for (const type of ['ID_CARD', 'SELFIE', 'TOOLS']) await upload(tech, type);
    await prisma.technicianDocument.updateMany({ where: { technicianId: tech.technician.id, type: 'TOOLS' }, data: { status: 'REUPLOAD', note: 'Too dark' } });
    expect((await submit(tech)).status).toBe(400);
  });
});

describe('T8 portfolio', () => {
  it('keeps up to six photos and removes one at a time', async () => {
    const tech = await createTechnician([]);
    for (let i = 1; i <= 6; i++) {
      const res = await api().put('/technician/documents/PORTFOLIO').set('Authorization', tech.token).send({ url: `/uploads/p${i}.jpg` });
      expect(res.status).toBe(200);
      expect(res.body.photos).toHaveLength(i);
    }
    expect((await api().put('/technician/documents/PORTFOLIO').set('Authorization', tech.token).send({ url: '/uploads/p7.jpg' })).status).toBe(400);

    const removed = await api().delete('/technician/documents/PORTFOLIO/photos').query({ url: '/uploads/p1.jpg' }).set('Authorization', tech.token);
    expect(removed.body.document).toMatchObject({ url: '/uploads/p2.jpg', status: 'PENDING' });
    expect(removed.body.document.photos).toHaveLength(5);
  });
});

describe('T9 boost and badge', () => {
  it('sells Promoted by the week and the Verified badge only to certified technicians', async () => {
    const tech = await createTechnician([]);
    const res = await api().get('/technician/promotions').set('Authorization', tech.token);
    expect(res.body.plans.map((p: any) => [p.plan, p.days, p.price])).toEqual([['WEEK', 7, 25000], ['TWO_WEEKS', 14, 50000], ['MONTH', 30, 100000]]);
    expect(res.body.badge).toMatchObject({ price: 49000, endsAt: null, canBuy: false });

    const buy = await api().post('/technician/promotions').set('Authorization', tech.token).send({ plan: 'BADGE' });
    expect(buy.status).toBe(400);

    await prisma.technician.update({ where: { id: tech.technician.id }, data: { isCertified: true } });
    expect((await api().get('/technician/promotions').set('Authorization', tech.token)).body.badge.canBuy).toBe(true);
  });

  it('shows a paid badge as Verified, apart from Promoted', async () => {
    const categoryId = (await createCategory()).id;
    const tech = await createTechnician([categoryId], { isCertified: true });
    const customer = await createCustomer();
    const now = Date.now();
    await prisma.promotion.create({
      data: { technicianId: tech.technician.id, plan: 'BADGE', days: 365, price: 49000, status: 'PAID', orderId: `PR-test-${now}`, startsAt: new Date(now - 1000), endsAt: new Date(now + 86_400_000) },
    });

    const profile = await api().get(`/technicians/${tech.technician.id}`).set('Authorization', customer.token);
    expect(profile.body).toMatchObject({ isVerified: true, isPromoted: false });
    const overview = await api().get('/technician/promotions').set('Authorization', tech.token);
    expect(overview.body.badge.endsAt).toBeTruthy();
    expect(overview.body.active).toBeNull();
  });
});
