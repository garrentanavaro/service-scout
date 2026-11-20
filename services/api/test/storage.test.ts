import fs from 'fs';
import path from 'path';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { api, createCustomer } from './helpers';

// A tiny valid PNG
const PNG = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==', 'base64');
const upload = (token: string) => api().post('/upload').set('Authorization', token).attach('photo', PNG, { filename: 'photo.png', contentType: 'image/png' });

afterEach(() => {
  vi.unstubAllEnvs();
  vi.restoreAllMocks();
});

describe('photo uploads', () => {
  it('keeps photos in the uploads folder when Supabase is not set up', async () => {
    const { token } = await createCustomer();
    const res = await upload(token);
    expect(res.status).toBe(200);
    expect(res.body.url).toMatch(/^\/uploads\/\d+-\d+\.png$/);
    const file = path.join(__dirname, '../uploads', path.basename(res.body.url));
    expect(fs.existsSync(file)).toBe(true);
    fs.unlinkSync(file);
  });

  it('puts photos in Supabase Storage online, and /uploads/<name> points there', async () => {
    vi.stubEnv('SUPABASE_URL', 'https://example.supabase.co/');
    vi.stubEnv('SUPABASE_SERVICE_ROLE_KEY', 'test-service-key');
    const calls: string[] = [];
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input: any, init?: any) => {
      calls.push(`${init?.method} ${String(input)}`);
      return new Response('{}', { status: 200 });
    });

    const { token } = await createCustomer();
    const res = await upload(token);
    expect(res.status).toBe(200);
    const name = path.basename(res.body.url);
    expect(calls).toContain(`POST https://example.supabase.co/storage/v1/object/uploads/${name}`);
    expect(fs.existsSync(path.join(__dirname, '../uploads', name))).toBe(false);

    const photo = await api().get(res.body.url);
    expect(photo.status).toBe(302);
    expect(photo.headers.location).toBe(`https://example.supabase.co/storage/v1/object/public/uploads/${name}`);
  });

  it('tells the app when Storage refuses the photo', async () => {
    vi.stubEnv('SUPABASE_URL', 'https://example.supabase.co');
    vi.stubEnv('SUPABASE_SERVICE_ROLE_KEY', 'test-service-key');
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input: any) =>
      new Response('{}', { status: String(input).includes('/object/') ? 500 : 200 }));
    const { token } = await createCustomer();
    expect((await upload(token)).status).toBe(502);
  });
});
