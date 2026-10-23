import * as bcrypt from 'bcrypt';
import request from 'supertest';
import { PrismaClient, Role } from '@prisma/client';
import app from '../src/app';
import { generateToken } from '../src/utils/jwt';

export const prisma = new PrismaClient();
export const api = () => request(app);

export const PASSWORD = 'password123';
// Low cost keeps the factories fast; login compares against any cost
const passwordHash = bcrypt.hashSync(PASSWORD, 4);

let seq = 0;
const next = () => ++seq;

/** "Bearer <token>" header value for a user. */
export const auth = (user: { id: string; role: Role }) => `Bearer ${generateToken({ userId: user.id, role: user.role })}`;

export async function createUser(role: Role, data: Partial<{ name: string; email: string; suspendedUntil: Date; suspendedIndefinitely: boolean }> = {}) {
  const n = next();
  const user = await prisma.user.create({
    data: {
      role,
      name: data.name ?? `${role.toLowerCase()} ${n}`,
      email: data.email ?? `${role.toLowerCase()}${n}@test.servicescout.id`,
      phone: `0812000${String(n).padStart(5, '0')}`,
      passwordHash,
      suspendedUntil: data.suspendedUntil,
      suspendedIndefinitely: data.suspendedIndefinitely,
    },
  });
  return { user, token: auth(user) };
}

export const createCustomer = (data: Parameters<typeof createUser>[1] = {}) => createUser('CUSTOMER', data);
export const createAdmin = () => createUser('ADMIN');

export async function createCategory(basePrice = 150_000, name = `Category ${next()}`) {
  return prisma.serviceCategory.create({ data: { name, basePrice } });
}

/** An approved, online technician near Jakarta who offers [categoryIds]. */
export async function createTechnician(categoryIds: string[], data: Partial<{
  name: string; rating: number; totalReviews: number; isCertified: boolean; approved: boolean; latitude: number; longitude: number;
}> = {}) {
  const { user, token } = await createUser('TECHNICIAN', { name: data.name });
  const technician = await prisma.technician.create({
    data: {
      userId: user.id,
      verificationStatus: data.approved === false ? 'PENDING' : 'APPROVED',
      isAvailable: true,
      rating: data.rating ?? 0,
      totalReviews: data.totalReviews ?? 0,
      isCertified: data.isCertified ?? false,
      latitude: data.latitude ?? -6.2,
      longitude: data.longitude ?? 106.8,
      services: { create: categoryIds.map(categoryId => ({ categoryId })) },
    },
  });
  return { user, technician, token };
}

/** A repair request from [customerToken] at the given spot, through the API. */
export async function createRequest(customerToken: string, categoryId: string, at = { latitude: -6.21, longitude: 106.81 }) {
  const res = await api().post('/repair-requests').set('Authorization', customerToken)
    .send({ categoryId, description: 'The unit makes a loud noise and stops cooling', ...at });
  if (res.status >= 300) throw new Error(`createRequest ${res.status}: ${JSON.stringify(res.body)}`);
  return res.body;
}

export const tomorrow = () => new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString();
