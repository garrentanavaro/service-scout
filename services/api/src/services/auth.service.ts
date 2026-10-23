import { PrismaClient, Role } from '@prisma/client';
import { hashPassword, comparePassword } from '../utils/password';
import { generateToken } from '../utils/jwt';
import { isSuspended, suspendedError } from '../utils/suspension';

const prisma = new PrismaClient();

export class AuthService {
  static async register(data: any) {
    const { email, phone, password, name, role } = data;

    // Check if email taken
    const existingEmail = await prisma.user.findUnique({ where: { email } });
    if (existingEmail) throw { code: 'EMAIL_TAKEN', message: 'Email already taken' };

    // Check if phone taken
    const existingPhone = await prisma.user.findUnique({ where: { phone } });
    if (existingPhone) throw { code: 'PHONE_TAKEN', message: 'Phone already taken' };

    const passwordHash = await hashPassword(password);

    // Technicians get their profile row right away (PENDING verification, offline)
    const user = await prisma.user.create({
      data: {
        email, phone, passwordHash, name, role,
        ...(role === Role.TECHNICIAN && { technicianProfile: { create: {} } }),
      },
    });

    const token = generateToken({ userId: user.id, role: user.role });

    return {
      token,
      user: { id: user.id, email: user.email, name: user.name, role: user.role }
    };
  }

  // Customers and technicians edit their name, phone and photo. Email is the login id, so it can't be changed here.
  static async updateMe(userId: string, data: { name?: string; phone?: string; avatarUrl?: string | null }) {
    const phone = data.phone?.trim();
    if (phone) {
      const taken = await prisma.user.findFirst({ where: { phone, NOT: { id: userId } } });
      if (taken) throw { code: 'PHONE_TAKEN', message: 'Phone already taken' };
    }
    return prisma.user.update({
      where: { id: userId },
      data: { name: data.name?.trim() || undefined, phone: phone || undefined, avatarUrl: data.avatarUrl },
      select: { id: true, email: true, phone: true, name: true, role: true, avatarUrl: true },
    });
  }

  static async changePassword(userId: string, currentPassword: string, newPassword: string) {
    const user = await prisma.user.findUnique({ where: { id: userId } });
    if (!user) throw { code: 'NOT_FOUND', message: 'User not found' };
    const isMatch = await comparePassword(currentPassword, user.passwordHash);
    if (!isMatch) throw { code: 'BAD_REQUEST', message: 'Current password is incorrect' };
    await prisma.user.update({ where: { id: userId }, data: { passwordHash: await hashPassword(newPassword) } });
  }

  static async login(data: any) {
    const { emailOrPhone, password } = data;

    const user = await prisma.user.findFirst({
      where: {
        OR: [
          { email: emailOrPhone },
          { phone: emailOrPhone }
        ]
      }
    });

    if (!user) throw { code: 'INVALID_CREDENTIALS', message: 'Invalid email/phone or password' };

    const isMatch = await comparePassword(password, user.passwordHash);
    if (!isMatch) throw { code: 'INVALID_CREDENTIALS', message: 'Invalid email/phone or password' };
    if (isSuspended(user)) throw suspendedError(user);

    const token = generateToken({ userId: user.id, role: user.role });

    return {
      token,
      user: { id: user.id, email: user.email, name: user.name, role: user.role, avatarUrl: user.avatarUrl }
    };
  }
}
