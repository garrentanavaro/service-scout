import { PrismaClient } from '@prisma/client';
import * as jwt from 'jsonwebtoken';
import { randomInt } from 'crypto';
import { hashPassword, comparePassword } from '../utils/password';
const prisma = new PrismaClient();

const CODE_TTL_MS = 10 * 60 * 1000;
export const RESEND_AFTER_S = 60;
const MAX_ATTEMPTS = 5;
// Signed with its own secret, so a reset token can never be used to log in
const resetSecret = () => (process.env.JWT_SECRET || 'fallback-secret') + ':password-reset';

/** "rina.wijaya@gmail.com" → "rin•••••@gmail.com" */
export function maskEmail(email: string) {
  const [name, domain] = email.split('@');
  if (!domain) return email;
  return name.slice(0, Math.min(3, name.length)) + '•••••@' + domain;
}

const invalidCode = () => ({ code: 'BAD_REQUEST', message: 'That code is wrong or has expired' });

export class PasswordResetService {
  /**
   * Sends a 6-digit code. There's no email service yet, so for the demo the code is printed in the
   * server log. The answer is the same whether or not the email exists, so it can't be used to
   * find out who has an account.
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
      console.log(`[password reset] code for ${user.email}: ${code} (valid 10 minutes)`);
    }
    return { sentTo: maskEmail(normalized), expiresInMinutes: CODE_TTL_MS / 60000, resendInSeconds: RESEND_AFTER_S };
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
