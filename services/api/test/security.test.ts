import { afterEach, describe, expect, it, vi } from 'vitest';
import { api, createAdmin, createUser } from './helpers';
import { generateToken } from '../src/utils/jwt';
import { isPublicDemoAccount } from '../src/middleware/demoReadOnly.middleware';

afterEach(() => { vi.unstubAllEnvs(); });

describe('JWT secret', () => {
  it('refuses to sign a token without JWT_SECRET instead of falling back to a default', () => {
    vi.stubEnv('JWT_SECRET', '');
    expect(() => generateToken({ userId: 'x', role: 'ADMIN' })).toThrow(/JWT_SECRET/);
  });
});

describe('published demo accounts', () => {
  it('knows which accounts have their password in the README', () => {
    expect(isPublicDemoAccount('admin@demo.servicescout.id')).toBe(true);
    expect(isPublicDemoAccount('Rina@Demo.ServiceScout.id')).toBe(true);
    expect(isPublicDemoAccount('admin@servicescout.com')).toBe(true);
    expect(isPublicDemoAccount('owner@servicescout.com')).toBe(false);
    expect(isPublicDemoAccount(undefined)).toBe(false);
  });

  it('lets the demo admin look around but not change anything online', async () => {
    vi.stubEnv('VERCEL', '1');
    const { token } = await createUser('ADMIN', { email: 'admin@demo.servicescout.id' });

    expect((await api().get('/admin/users').set('Authorization', token)).status).toBe(200);
    const res = await api().patch('/admin/pricing').set('Authorization', token).send({});
    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('DEMO_READ_ONLY');
  });

  it('stops anyone from changing a demo account password online', async () => {
    vi.stubEnv('VERCEL', '1');
    const { token } = await createUser('CUSTOMER', { email: 'rina@demo.servicescout.id' });
    const res = await api().patch('/auth/password').set('Authorization', token)
      .send({ currentPassword: 'password123', newPassword: 'taken-over1' });
    expect(res.status).toBe(403);
  });

  it('leaves real admins online, and every account locally, as they were', async () => {
    vi.stubEnv('VERCEL', '1');
    const real = await createAdmin();
    expect((await api().patch('/admin/pricing').set('Authorization', real.token).send({})).status).not.toBe(403);

    vi.unstubAllEnvs();
    const { token } = await createUser('ADMIN', { email: 'admin2@demo.servicescout.id' });
    expect((await api().patch('/admin/pricing').set('Authorization', token).send({})).status).not.toBe(403);
  });
});

describe('rate limits', () => {
  it('blocks an address after 20 failed logins', async () => {
    vi.stubEnv('VITEST', ''); // the limits are off for the rest of the suite
    for (let i = 0; i < 20; i++) {
      expect((await api().post('/auth/login').send({ emailOrPhone: 'nobody@test.servicescout.id', password: 'wrong-pass' })).status).toBe(401);
    }
    const blocked = await api().post('/auth/login').send({ emailOrPhone: 'nobody@test.servicescout.id', password: 'wrong-pass' });
    expect(blocked.status).toBe(429);
    expect(blocked.body.error.code).toBe('TOO_MANY_REQUESTS');
  });
});
