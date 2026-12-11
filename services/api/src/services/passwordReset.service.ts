import { PrismaClient } from '@prisma/client';
import * as jwt from 'jsonwebtoken';
import { randomInt } from 'crypto';
import { hashPassword, comparePassword } from '../utils/password';
import { getJwtSecret } from '../utils/jwt';
import { MailService, mailMode } from './mail.service';
const prisma = new PrismaClient();

const CODE_TTL_MS = 10 * 60 * 1000;
export const RESEND_AFTER_S = 60;
const MAX_ATTEMPTS = 5;
// Signed with its own secret, so a reset token can never be used to log in
const resetSecret = () => getJwtSecret() + ':password-reset';

/** "rina.wijaya@gmail.com" → "rin•••••@gmail.com" */
export function maskEmail(email: string) {
  const [name, domain] = email.split('@');
  if (!domain) return email;
  return name.slice(0, Math.min(3, name.length)) + '•••••@' + domain;
}

const invalidCode = () => ({ code: 'BAD_REQUEST', message: 'That code is wrong or has expired' });

export class PasswordResetService {
  /**
   * Emails a 6-digit code (see MailService for SMTP or Ethereal). Without any mail setup, as in local
   * development, the code is printed in the server log instead. The answer is the same whether or
   * not the email exists, so it can't be used to find out who has an account.
   */
  static async request(email: string) {
    const normalized = email.trim().toLowerCase();
    const user = await prisma.user.findFirst({ where: { email: { equals: normalized, mode: 'insensitive' } } });
    if (user) {
      const recent = await prisma.passwordReset.findFirst({
        where: { userId: user.id, usedAt: null, createdAt: { gt: new Date(Date.now() - RESEND_AFTER_S * 1000) } },
      });
      if (recent) throw { code: 'TOO_MANY_REQUESTS', message: 'Wait a minute before asking for a new code' };
      const code = randomInt(0, 1_000_000).toString().padStart(6, '0');
      await prisma.$transaction([
        // A new code replaces any older one
        prisma.passwordReset.updateMany({ where: { userId: user.id, usedAt: null }, data: { usedAt: new Date() } }),
        prisma.passwordReset.create({ data: { userId: user.id, codeHash: await hashPassword(code), expiresAt: new Date(Date.now() + CODE_TTL_MS) } }),
      ]);
      const minutes = CODE_TTL_MS / 60000;
      const emailed = await MailService.send(MailService.passwordResetCode(user.email, user.name, code, minutes));
      // Never log codes when email is set up: logs are often kept and shared
      if (mailMode() === 'none') console.log(`[password reset] code for ${user.email}: ${code} (valid ${minutes} minutes)`);
      else if (!emailed) console.error(`[password reset] the code email to ${user.email} could not be sent`);
    }
    // byEmail depends only on the server's setup, so it says nothing about the account
    return { sentTo: maskEmail(normalized), expiresInMinutes: CODE_TTL_MS / 60000, resendInSeconds: RESEND_AFTER_S, byEmail: mailMode() !== 'none' };
  }

  /** AD7 "Send password reset email": the same code, started by an admin for a customer or technician. */
  static async requestForUser(userId: string) {
    const user = await prisma.user.findUnique({ where: { id: userId } });
    if (!user || user.role === 'ADMIN') throw { code: 'NOT_FOUND', message: 'User not found' };
    return this.request(user.email);
  }

  /** Checks the code; a right code gives a short-lived token for setting the new password. */
  static async verify(email: string, code: string) {
    const user = await prisma.user.findFirst({ where: { email: { equals: email.trim(), mode: 'insensitive' } } });
    if (!user) throw invalidCode();
    const reset = await prisma.passwordReset.findFirst({
      where: { userId: user.id, usedAt: null, expiresAt: { gt: new Date() } },
      orderBy: { createdAt: 'desc' },
    });
    if (!reset || reset.attempts >= MAX_ATTEMPTS) throw invalidCode();
    if (!(await comparePassword(code, reset.codeHash))) {
      await prisma.passwordReset.update({ where: { id: reset.id }, data: { attempts: { increment: 1 } } });
      throw invalidCode();
    }
    await prisma.passwordReset.update({ where: { id: reset.id }, data: { verifiedAt: new Date() } });
    const resetToken = jwt.sign({ resetId: reset.id }, resetSecret(), { expiresIn: '15m' });
    return { resetToken };
  }

  /** Sets the new password once; the token stops working afterwards. */
  static async reset(resetToken: string, newPassword: string) {
    let resetId: string;
    try {
      resetId = (jwt.verify(resetToken, resetSecret()) as { resetId: string }).resetId;
    } catch {
      throw { code: 'BAD_REQUEST', message: 'This reset link has expired. Ask for a new code.' };
    }
    const reset = await prisma.passwordReset.findUnique({ where: { id: resetId } });
    if (!reset || !reset.verifiedAt || reset.usedAt) throw { code: 'BAD_REQUEST', message: 'This reset link has expired. Ask for a new code.' };
    const passwordHash = await hashPassword(newPassword);
    const { count } = await prisma.passwordReset.updateMany({ where: { id: resetId, usedAt: null }, data: { usedAt: new Date() } });
    if (count === 0) throw { code: 'BAD_REQUEST', message: 'This reset link has expired. Ask for a new code.' };
    const user = await prisma.user.update({ where: { id: reset.userId }, data: { passwordHash }, select: { email: true } });
    return { email: user.email };
  }
}
