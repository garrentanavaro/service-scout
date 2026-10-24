import * as bcrypt from 'bcrypt';
import { describe, expect, it, vi } from 'vitest';
import { MailService } from '../src/services/mail.service';
import { api, createAdmin, createCustomer, PASSWORD, prisma } from './helpers';

const HOUR = 60 * 60 * 1000;

describe('register and login', () => {
  it('registers a customer and logs in with email or phone', async () => {
    const reg = await api().post('/auth/register')
      .send({ email: 'rina@test.servicescout.id', phone: '081299990001', password: 'secret1', name: 'Rina', role: 'CUSTOMER' });
    expect(reg.status).toBe(201);
    expect(reg.body.token).toBeTruthy();

    for (const id of ['rina@test.servicescout.id', '081299990001']) {
      const login = await api().post('/auth/login').send({ emailOrPhone: id, password: 'secret1' });
      expect(login.status).toBe(200);
      expect(login.body.user.role).toBe('CUSTOMER');
    }
  });

  it('gives a technician a pending, offline profile', async () => {
    const reg = await api().post('/auth/register')
      .send({ email: 'budi@test.servicescout.id', phone: '081299990002', password: 'secret1', name: 'Budi', role: 'TECHNICIAN' });
    expect(reg.status).toBe(201);
    const tech = await prisma.technician.findFirst({ where: { user: { email: 'budi@test.servicescout.id' } } });
    expect(tech).toMatchObject({ verificationStatus: 'PENDING', isAvailable: false });
  });

  it('refuses a taken email and admin sign-ups', async () => {
    const { user } = await createCustomer();
    const taken = await api().post('/auth/register')
      .send({ email: user.email, phone: '081299990003', password: 'secret1', name: 'Copy', role: 'CUSTOMER' });
    expect(taken.status).toBe(409);
    const admin = await api().post('/auth/register')
      .send({ email: 'boss@test.servicescout.id', phone: '081299990004', password: 'secret1', name: 'Boss', role: 'ADMIN' });
    expect(admin.status).toBe(400);
  });

  it('rejects a wrong password with the same message as an unknown account', async () => {
    const { user } = await createCustomer();
    const wrong = await api().post('/auth/login').send({ emailOrPhone: user.email, password: 'nope' });
    const unknown = await api().post('/auth/login').send({ emailOrPhone: 'nobody@test.servicescout.id', password: 'nope' });
    expect(wrong.status).toBe(401);
    expect(unknown.status).toBe(401);
    expect(wrong.body.error.message).toBe(unknown.body.error.message);
  });
});

describe('suspension', () => {
  it('blocks login and every endpoint while suspended', async () => {
    const until = new Date(Date.now() + 2 * HOUR);
    const { user, token } = await createCustomer({ suspendedUntil: until });

    const login = await api().post('/auth/login').send({ emailOrPhone: user.email, password: PASSWORD });
    expect(login.status).toBe(403);
    expect(login.body.error).toMatchObject({ code: 'ACCOUNT_SUSPENDED', indefinite: false, suspendedUntil: until.toISOString() });

    // A token issued before the suspension stops working too
    const me = await api().get('/auth/me').set('Authorization', token);
    expect(me.status).toBe(403);
  });

  it('lets the user back in once the suspension has passed', async () => {
    const { user } = await createCustomer({ suspendedUntil: new Date(Date.now() - HOUR) });
    const login = await api().post('/auth/login').send({ emailOrPhone: user.email, password: PASSWORD });
    expect(login.status).toBe(200);
  });

  it('reports an indefinite suspension without an end date', async () => {
    const { user } = await createCustomer({ suspendedIndefinitely: true });
    const login = await api().post('/auth/login').send({ emailOrPhone: user.email, password: PASSWORD });
    expect(login.status).toBe(403);
    expect(login.body.error).toMatchObject({ indefinite: true, suspendedUntil: null });
  });
});

describe('forgot password', () => {
  /** A code we know, as if it had just been sent (the real one only goes to the server log). */
  async function issueCode(userId: string, code = '123456') {
    return prisma.passwordReset.create({
      data: { userId, codeHash: bcrypt.hashSync(code, 4), expiresAt: new Date(Date.now() + 10 * 60 * 1000) },
    });
  }

  it('answers the same for an unknown email, so it cannot reveal accounts', async () => {
    const { user } = await createCustomer();
    const known = await api().post('/auth/forgot-password').send({ email: user.email });
    const unknown = await api().post('/auth/forgot-password').send({ email: 'ghost@test.servicescout.id' });
    expect(known.status).toBe(200);
    expect(unknown.status).toBe(200);
    expect(Object.keys(known.body).sort()).toEqual(Object.keys(unknown.body).sort());
    expect(await prisma.passwordReset.count({ where: { userId: user.id } })).toBe(1);
  });

  it('asks to wait a minute before sending another code', async () => {
    const { user } = await createCustomer();
    await api().post('/auth/forgot-password').send({ email: user.email });
    const again = await api().post('/auth/forgot-password').send({ email: user.email });
    expect(again.status).toBe(429);
  });

  it('resets the password with the right code, once', async () => {
    const { user } = await createCustomer();
    await issueCode(user.id);

    const verify = await api().post('/auth/verify-reset-code').send({ email: user.email, code: '123456' });
    expect(verify.status).toBe(200);
    const { resetToken } = verify.body;

    const reset = await api().post('/auth/reset-password').send({ resetToken, newPassword: 'brandnew1' });
    expect(reset.status).toBe(200);
    expect((await api().post('/auth/login').send({ emailOrPhone: user.email, password: 'brandnew1' })).status).toBe(200);
    expect((await api().post('/auth/login').send({ emailOrPhone: user.email, password: PASSWORD })).status).toBe(401);

    const reuse = await api().post('/auth/reset-password').send({ resetToken, newPassword: 'another1' });
    expect(reuse.status).toBe(400);
  });

  it('locks the code after 5 wrong tries, even for the right code', async () => {
    const { user } = await createCustomer();
    await issueCode(user.id);
    for (let i = 0; i < 5; i++) {
      const wrong = await api().post('/auth/verify-reset-code').send({ email: user.email, code: '000000' });
      expect(wrong.status).toBe(400);
    }
    const right = await api().post('/auth/verify-reset-code').send({ email: user.email, code: '123456' });
    expect(right.status).toBe(400);
  });

  it('does not accept a reset token as a login token', async () => {
    const { user } = await createCustomer();
    await issueCode(user.id);
    const { resetToken } = (await api().post('/auth/verify-reset-code').send({ email: user.email, code: '123456' })).body;
    const me = await api().get('/auth/me').set('Authorization', `Bearer ${resetToken}`);
    expect(me.status).toBe(401);
  });
});

describe('reset codes by email', () => {
  const withSmtp = async (run: () => Promise<void>) => {
    process.env.SMTP_HOST = 'smtp.test.invalid';
    try { await run(); } finally { delete process.env.SMTP_HOST; }
  };

  it('emails the code instead of logging it when email is set up', async () => {
    const { user } = await createCustomer({ name: 'Rina Wijaya' });
    const send = vi.spyOn(MailService, 'send').mockResolvedValue(true);
    const log = vi.mocked(console.log);
    log.mockClear();
    try {
      await withSmtp(async () => {
        const res = await api().post('/auth/forgot-password').send({ email: user.email });
        expect(res.body).toMatchObject({ byEmail: true, expiresInMinutes: 10 });
        // The emailed code is the one that works
        const mail = send.mock.calls[0][0];
        expect(mail.to).toBe(user.email);
        const code = mail.subject.slice(0, 6);
        expect(mail.text).toContain(code);
        expect(mail.html).toContain(code);
        expect(log.mock.calls.flat().join(' ')).not.toContain(code);
        expect((await api().post('/auth/verify-reset-code').send({ email: user.email, code })).status).toBe(200);
      });
    } finally {
      send.mockRestore();
    }
  });

  it('answers the same for an unknown email, with or without email set up', async () => {
    const send = vi.spyOn(MailService, 'send').mockResolvedValue(true);
    try {
      await withSmtp(async () => {
        const res = await api().post('/auth/forgot-password').send({ email: 'ghost2@test.servicescout.id' });
        expect(res.body.byEmail).toBe(true);
        expect(send).not.toHaveBeenCalled();
      });
      expect((await api().post('/auth/forgot-password').send({ email: 'ghost3@test.servicescout.id' })).body.byEmail).toBe(false);
    } finally {
      send.mockRestore();
    }
  });

  it('keeps names out of the HTML as markup', () => {
    const mail = MailService.passwordResetCode('a@b.c', '<b>Eve</b> Smith', '123456', 10);
    expect(mail.html).toContain('&lt;b&gt;Eve&lt;/b&gt;');
    expect(mail.html).not.toContain('<b>Eve</b>');
  });

  it("lets an admin send a code to a customer's email (AD7), within the same limits", async () => {
    const admin = await createAdmin();
    const { user, token } = await createCustomer();
    const sendReset = (as: string, id: string) => api().post(`/admin/users/${id}/send-password-reset`).set('Authorization', as);

    const res = await sendReset(admin.token, user.id);
    expect(res.status).toBe(200);
    expect(res.body.sentTo).toMatch(/•••••@test\.servicescout\.id$/);
    expect(await prisma.passwordReset.count({ where: { userId: user.id } })).toBe(1);
    expect((await sendReset(admin.token, user.id)).status).toBe(429);

    expect((await sendReset(token, user.id)).status).toBe(403);
    expect((await sendReset(admin.token, admin.user.id)).status).toBe(404);
  });
});
