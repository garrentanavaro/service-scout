import { PrismaClient } from '@prisma/client';
const prisma = new PrismaClient();

export class TechnicianService {
  static async getById(id: string) {
    return prisma.technician.findUnique({
      where: { id },
      include: {
        user: { select: { id: true, name: true, email: true } },
        services: { include: { category: true } }
      }
    });
  }

  static async getReviews(technicianId: string, page = 1, limit = 10) {
    const skip = (page - 1) * limit;
    const [reviews, total] = await prisma.$transaction([
      prisma.review.findMany({
        where: { technicianId },
        orderBy: { createdAt: 'desc' },
        skip,
        take: limit,
        include: {
          customer: { select: { id: true, name: true } }
        }
      }),
      prisma.review.count({ where: { technicianId } })
    ]);
    return { reviews, total, page, totalPages: Math.ceil(total / limit) };
  }
}
