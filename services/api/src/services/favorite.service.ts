import { PrismaClient } from '@prisma/client';
import { PricingService } from './pricing.service';
const prisma = new PrismaClient();

export class FavoriteService {
  /** Saved technicians, newest first, with how many jobs each finished for this customer. */
  static async list(customerId: string) {
    const favorites = await prisma.favoriteTechnician.findMany({
      where: { customerId },
      orderBy: { createdAt: 'desc' },
      include: {
        technician: {
          include: {
            user: { select: { id: true, name: true, avatarUrl: true } },
            services: { include: { category: true } },
            bookings: { where: { customerId, status: 'COMPLETED' }, select: { id: true } },
          },
        },
      },
    });
    const [settings, jobs] = await Promise.all([
      PricingService.settings(),
      PricingService.completedJobs(favorites.map(f => f.technicianId)),
    ]);
    const fromPrice = (t: (typeof favorites)[number]['technician']) => {
      const facts = { ...t, completedJobs: jobs.get(t.id) ?? 0 };
      const prices = t.services.map(s => PricingService.priceFor(s.category.basePrice, facts, settings).finalPrice);
      return prices.length ? Math.min(...prices) : t.basePrice;
    };
    return favorites.map(({ technician: t, createdAt }) => ({
      id: t.id,
      userId: t.userId,
      name: t.user.name,
      avatarUrl: t.user.avatarUrl,
      bio: t.bio,
      rating: t.rating,
      totalReviews: t.totalReviews,
      basePrice: fromPrice(t),
      isCertified: t.isCertified,
      isAvailable: t.isAvailable,
      serviceCategories: t.services.map(s => s.category.name),
      completedWithYou: t.bookings.length,
      savedAt: createdAt,
    }));
  }

  /** Saving twice is fine: the heart only ever means "saved". */
  static async save(customerId: string, technicianId: string) {
    const tech = await prisma.technician.findUnique({ where: { id: technicianId } });
    if (!tech || tech.verificationStatus !== 'APPROVED') {
      throw { code: 'NOT_FOUND', message: 'Technician not found' };
    }
    await prisma.favoriteTechnician.upsert({
      where: { customerId_technicianId: { customerId, technicianId } },
      create: { customerId, technicianId },
      update: {},
    });
    return { technicianId, isFavorite: true };
  }

  static async remove(customerId: string, technicianId: string) {
    await prisma.favoriteTechnician.deleteMany({ where: { customerId, technicianId } });
    return { technicianId, isFavorite: false };
  }

  static async idsFor(customerId: string): Promise<Set<string>> {
    const rows = await prisma.favoriteTechnician.findMany({ where: { customerId }, select: { technicianId: true } });
    return new Set(rows.map(r => r.technicianId));
  }

  static async isFavorite(customerId: string, technicianId: string) {
    const row = await prisma.favoriteTechnician.findUnique({
      where: { customerId_technicianId: { customerId, technicianId } },
    });
    return row !== null;
  }
}
