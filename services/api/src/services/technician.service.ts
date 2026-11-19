import { PrismaClient } from '@prisma/client';
import { FavoriteService } from './favorite.service';
import { technicianEarning } from './booking.service';
import { PricingService } from './pricing.service';
import { PromotionService } from './promotion.service';
import { SubscriptionService } from './subscription.service';
import { WatchService } from './watch.service';

const prisma = new PrismaClient();

export class TechnicianService {
  /**
   * The technician row for a TECHNICIAN user. Accounts registered before profiles were
   * created at sign-up have none, so one is created on first use (PENDING, offline).
   */
  private static async findOrCreateByUser(userId: string) {
    const existing = await prisma.technician.findUnique({ where: { userId } });
    if (existing) return existing;
    const user = await prisma.user.findUnique({ where: { id: userId } });
    if (!user || user.role !== 'TECHNICIAN') throw { code: 'NOT_FOUND', message: 'Technician profile not found' };
    return prisma.technician.create({ data: { userId } });
  }

  // Public profile: only approved technicians, and no contact details.
  // isFavorite tells the viewing customer whether they saved this technician.
  static async getById(id: string, viewerId?: string) {
    const tech = await prisma.technician.findUnique({
      where: { id },
      include: {
        user: { select: { id: true, name: true, avatarUrl: true } },
        services: { include: { category: true } }
      }
    });
    if (!tech || tech.verificationStatus !== 'APPROVED') {
      throw { code: 'NOT_FOUND', message: 'Technician not found' };
    }
    const isFavorite = viewerId ? await FavoriteService.isFavorite(viewerId, id) : false;
    const isPromoted = (await PromotionService.promotedIds([id])).has(id);
    const isVerified = (await PromotionService.verifiedIds([id])).has(id);
    return { ...tech, isFavorite, isPromoted, isVerified };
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

  static async getProfile(userId: string) {
    await this.findOrCreateByUser(userId);
    const tech = await prisma.technician.findUnique({
      where: { userId },
      include: {
        user: { select: { id: true, name: true, email: true, phone: true, avatarUrl: true } },
        services: { include: { category: true } },
        documents: true,
      }
    });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician profile not found' };
    // Prices are set by the rules, not by the technician: show what they come out to per service
    const [settings, jobs, promoted, promotion] = await Promise.all([
      PricingService.settings(),
      PricingService.completedJobs([tech.id]),
      PromotionService.promotedIds([tech.id]),
      prisma.promotion.findFirst({ where: { technicianId: tech.id, status: 'PAID', endsAt: { gt: new Date() }, plan: { not: 'BADGE' } }, orderBy: { endsAt: 'desc' } }),
    ]);
    const facts = { ...tech, completedJobs: jobs.get(tech.id) ?? 0 };
    const { adjustments, totalPercent } = PricingService.adjustmentsFor(facts, settings);
    return {
      ...tech,
      isPromoted: promoted.has(tech.id),
      promotedUntil: promotion?.endsAt ?? null,
      pricing: {
        adjustments,
        totalPercent,
        prices: tech.services.map(s => ({
          categoryId: s.categoryId,
          categoryName: s.category.name,
          standardPrice: s.category.basePrice,
          price: PricingService.priceFor(s.category.basePrice, facts, settings).finalPrice,
        })),
      },
    };
  }

  static async updateProfile(userId: string, data: any) {
    const tech = await this.findOrCreateByUser(userId);

    // basePrice is no longer set here: prices come from the category standard price and the pricing rules
    const { bio, serviceAreas, categoryIds, latitude, longitude } = data;

    // Update base fields
    const updated = await prisma.technician.update({
      where: { id: tech.id },
      data: {
        ...(bio !== undefined && { bio }),
        ...(serviceAreas !== undefined && { serviceAreas }),
        ...(latitude !== undefined && longitude !== undefined && { latitude, longitude })
      }
    });

    // Update categories if provided
    if (categoryIds) {
      await prisma.technicianService.deleteMany({ where: { technicianId: tech.id } });
      if (categoryIds.length > 0) {
        await prisma.technicianService.createMany({
          data: categoryIds.map((categoryId: string) => ({
            technicianId: tech.id,
            categoryId
          }))
        });
      }
    }

    if (latitude !== undefined) await WatchService.technicianAvailable(tech.id);
    return this.getProfile(userId);
  }

  static async updateAvailability(userId: string, isAvailable: boolean) {
    const tech = await this.findOrCreateByUser(userId);

    const updated = await prisma.technician.update({
      where: { id: tech.id },
      data: { isAvailable },
      include: {
        user: { select: { id: true, name: true, email: true, phone: true, avatarUrl: true } },
        services: { include: { category: true } }
      }
    });
    if (isAvailable) await WatchService.technicianAvailable(tech.id);
    return updated;
  }

  static async getBookings(userId: string) {
    const tech = await this.findOrCreateByUser(userId);

    return prisma.booking.findMany({
      where: { technicianId: tech.id },
      orderBy: { scheduledAt: 'desc' },
      include: {
        customer: { select: { id: true, name: true, email: true, phone: true, avatarUrl: true } },
        repairRequest: { include: { category: true } },
        review: true,
        events: { orderBy: { createdAt: 'asc' } },
        photos: { orderBy: { createdAt: 'asc' } },
        extraCharges: { orderBy: { createdAt: 'asc' } },
        payment: true,
      }
    });
  }

  static async getBookingById(userId: string, bookingId: string) {
    const tech = await this.findOrCreateByUser(userId);

    const booking = await prisma.booking.findUnique({
      where: { id: bookingId },
      include: {
        customer: { select: { id: true, name: true, email: true, phone: true, avatarUrl: true } },
        repairRequest: { include: { category: true } },
        review: true,
        events: { orderBy: { createdAt: 'asc' } },
        photos: { orderBy: { createdAt: 'asc' } },
        extraCharges: { orderBy: { createdAt: 'asc' } },
        payment: true,
      }
    });

    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.technicianId !== tech.id) throw { code: 'FORBIDDEN', message: 'Not your booking' };

    return booking;
  }

  static async getEarnings(userId: string) {
    const tech = await this.findOrCreateByUser(userId);

    // Finished jobs, plus stopped ones that pay the check fee
    const completedBookings = await prisma.booking.findMany({
      where: { technicianId: tech.id, status: { in: ['COMPLETED', 'STOPPED'] } },
      include: {
        customer: { select: { name: true } },
        repairRequest: { include: { category: true } },
        review: { select: { rating: true } },
        // When the job actually ended (updatedAt also moves when the customer pays later)
        events: { where: { type: { in: ['COMPLETED', 'STOPPED'] } }, orderBy: { createdAt: 'asc' }, take: 1, select: { createdAt: true } }
      },
      orderBy: { updatedAt: 'desc' }
    });

    // Finished maintenance-plan visits are paid per visit (their payout is already after the commission)
    const planVisits = await SubscriptionService.completedVisits(tech.id);

    const now = new Date();
    const firstDayOfMonth = new Date(now.getFullYear(), now.getMonth(), 1);

    const bookingsList = [
      ...completedBookings.map(b => ({
        id: b.id,
        completedAt: (b.events[0]?.createdAt ?? b.updatedAt).toISOString(),
        totalPrice: b.totalPrice,
        earned: technicianEarning(b.totalPrice, b.status === 'STOPPED'),
        checkVisit: b.status === 'STOPPED',
        planVisit: false,
        customerName: b.customer.name,
        categoryName: b.repairRequest.category.name,
        rating: b.review?.rating ?? null
      })),
      ...planVisits.map(v => ({
        id: v.id,
        completedAt: (v.completedAt ?? v.scheduledAt).toISOString(),
        totalPrice: v.payout,
        earned: v.payout,
        checkVisit: false,
        planVisit: true,
        customerName: v.subscription.customer.name,
        categoryName: `${v.subscription.plan.name} plan · visit ${v.number} of ${v.subscription.visitsTotal}`,
        rating: null
      })),
    ].sort((a, b) => b.completedAt.localeCompare(a.completedAt));

    const total = bookingsList.reduce((sum, e) => sum + e.earned, 0);
    const thisMonth = bookingsList.filter(e => new Date(e.completedAt) >= firstDayOfMonth).reduce((sum, e) => sum + e.earned, 0);

    return {
      total,
      thisMonth,
      completedCount: bookingsList.length,
      bookings: bookingsList
    };
  }
}
