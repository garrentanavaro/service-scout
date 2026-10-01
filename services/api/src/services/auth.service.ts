import { PrismaClient, Role } from '@prisma/client';
import { hashPassword, comparePassword } from '../utils/password';
import { generateToken } from '../utils/jwt';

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

    const token = generateToken({ userId: user.id, role: user.role });

    return {
      token,
      user: { id: user.id, email: user.email, name: user.name, role: user.role }
    };
  }
}
