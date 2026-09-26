import { PrismaClient } from '@prisma/client';
const prisma = new PrismaClient();

export class CategoryService {
  static async getAll() {
    return prisma.serviceCategory.findMany({
      orderBy: { name: 'asc' },
    });
  }
}
