import { WatchService } from './watch.service';
import { PrismaClient, VerificationStatus } from '@prisma/client';
import { bookingInclude } from './booking.service';
import { isSuspended } from '../utils/suspension';
import { PricingService } from './pricing.service';
import { CHECK_COMMISSION_RATE, COMMISSION_RATE } from './booking.service';
import { DocumentService } from './document.service';
const prisma = new PrismaClient();

const technicianInclude = {
  user: { select: { id: true, name: true, email: true, phone: true, avatarUrl: true } },
  services: { include: { category: true } },
  documents: { orderBy: { type: 'asc' as const } },
  promotions: { where: { status: 'PAID' as const }, orderBy: { endsAt: 'desc' as const }, take: 1 },
  _count: { select: { bookings: { where: { status: 'COMPLETED' as const } } } },
};

// Flattens a technician row into what the admin screens show
function toAdminTechnician(t: any, settings: Awaited<ReturnType<typeof PricingService.settings>>) {
  const facts = { ...t, completedJobs: t._count.bookings };
  const promotedUntil = t.promotions[0]?.endsAt;
  return {
    id: t.id,
    userId: t.userId,
    name: t.user.name,
    email: t.user.email,
    phone: t.user.phone,
    avatarUrl: t.user.avatarUrl,
    bio: t.bio,
    serviceAreas: t.serviceAreas,
    basePrice: t.basePrice,
    verificationStatus: t.verificationStatus,
    isAvailable: t.isAvailable,
    rating: t.rating,
    totalReviews: t.totalReviews,
    latitude: t.latitude,
    longitude: t.longitude,
    joinedAt: t.createdAt,
    jobsDone: t._count.bookings,
    isCertified: t.isCertified,
    promotedUntil: promotedUntil && promotedUntil > new Date() ? promotedUntil : null,
    documents: t.documents,
    services: t.services.map((s: any) => ({
      category: s.category,
      price: PricingService.priceFor(s.category.basePrice, facts, settings).finalPrice,
    })),
  };
}

function toAdminCategory(c: any) {
  return {
    id: c.id,
    name: c.name,
    description: c.description,
    basePrice: c.basePrice,
    technicianCount: c._count.technicians,
  };
}

const userInclude = {
  technicianProfile: {
    select: {
      id: true, verificationStatus: true, rating: true, totalReviews: true, serviceAreas: true,
      _count: { select: { bookings: { where: { status: 'COMPLETED' as const } } } },
    },
  },
  _count: { select: { bookingsAsCustomer: true } },
};

// A customer or technician as the admin's Users screen shows them
function toAdminUser(u: any) {
  const tech = u.technicianProfile;
  return {
    id: u.id,
    name: u.name,
    email: u.email,
    phone: u.phone,
    avatarUrl: u.avatarUrl,
    role: u.role,
    joinedAt: u.createdAt,
    isSuspended: isSuspended(u),
    suspendedAt: u.suspendedAt,
    suspendedUntil: u.suspendedUntil,
    suspendedIndefinitely: u.suspendedIndefinitely,
    suspensionReason: u.suspensionReason,
    // Customers: bookings made. Technicians: jobs completed.
    bookingCount: tech ? tech._count.bookings : u._count.bookingsAsCustomer,
    technicianId: tech?.id ?? null,
    verificationStatus: tech?.verificationStatus ?? null,
    rating: tech?.rating ?? null,
    totalReviews: tech?.totalReviews ?? null,
    serviceArea: tech?.serviceAreas?.[0] ?? null,
  };
}

// Counts approved technicians only: that's who customers can actually be matched with
const categoryInclude = {
  _count: { select: { technicians: { where: { technician: { verificationStatus: 'APPROVED' as const } } } } },
};

export class AdminService {
  // TECHNICIANS
  static async getTechnicians() {
    const technicians = await prisma.technician.findMany({
      include: technicianInclude,
      orderBy: { createdAt: 'desc' },
    });
    const settings = await PricingService.settings();
    return technicians.map(t => toAdminTechnician(t, settings));
  }

  static async setVerification(technicianId: string, status: VerificationStatus) {
    const tech = await prisma.technician.findUnique({ where: { id: technicianId } });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician not found' };

    const updated = await prisma.technician.update({
      where: { id: technicianId },
      // A technician who isn't approved can't stay online
      data: { verificationStatus: status, ...(status !== 'APPROVED' && { isAvailable: false }) },
      include: technicianInclude,
    });
    if (status === 'APPROVED') await WatchService.technicianAvailable(technicianId);
    return toAdminTechnician(updated, await PricingService.settings());
  }

  // DOCUMENTS (AD3)
  static async reviewDocument(documentId: string, status: 'ACCEPTED' | 'REUPLOAD', note?: string | null) {
    return DocumentService.review(documentId, status, note);
  }

  // PRICING RULES (AD9)
  static async getPricing() {
    return PricingService.settings();
  }

  static async updatePricing(data: any) {
    return PricingService.updateSettings(data);
  }

  // BOOKINGS
  static async getBookings() {
    return prisma.booking.findMany({
      orderBy: { scheduledAt: 'desc' },
      include: bookingInclude,
    });
  }

  static async cancelBooking(bookingId: string) {
    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (!['PENDING_ACCEPTANCE', 'RESCHEDULE_PROPOSED', 'SCHEDULED', 'ON_THE_WAY'].includes(booking.status)) {
      throw { code: 'BAD_REQUEST', message: 'Booking cannot be cancelled at this stage' };
    }

    // Same as a customer cancel: the request reopens so the customer can book someone else
    const [updated] = await prisma.$transaction([
      prisma.booking.update({
        where: { id: bookingId },
        data: {
          status: 'CANCELLED', cancelledBy: 'ADMIN',
          techLatitude: null, techLongitude: null, techLocationAt: null,
          events: { create: { type: 'CANCELLED', actorRole: 'ADMIN' } },
        },
        include: bookingInclude,
      }),
      prisma.repairRequest.update({
        where: { id: booking.repairRequestId },
        data: { status: 'PENDING' },
      }),
    ]);
    return updated;
  }

  // CATEGORIES
  static async getCategories() {
    const categories = await prisma.serviceCategory.findMany({
      include: categoryInclude,
      orderBy: { name: 'asc' },
    });
    return categories.map(toAdminCategory);
  }

  private static async assertNameFree(name: string, exceptId?: string) {
    const clash = await prisma.serviceCategory.findFirst({
      where: { name: { equals: name, mode: 'insensitive' }, ...(exceptId && { NOT: { id: exceptId } }) },
    });
    if (clash) throw { code: 'CONFLICT', message: 'A category with this name already exists' };
  }

  static async createCategory(data: { name: string; description?: string | null; basePrice: number }) {
    const name = data.name.trim();
    await this.assertNameFree(name);
    const created = await prisma.serviceCategory.create({
      data: { name, description: data.description?.trim() || null, basePrice: data.basePrice },
      include: categoryInclude,
    });
    return toAdminCategory(created);
  }

  static async updateCategory(id: string, data: { name: string; description?: string | null; basePrice: number }) {
    const existing = await prisma.serviceCategory.findUnique({ where: { id } });
    if (!existing) throw { code: 'NOT_FOUND', message: 'Category not found' };
    const name = data.name.trim();
    await this.assertNameFree(name, id);
    const updated = await prisma.serviceCategory.update({
      where: { id },
      data: { name, description: data.description?.trim() || null, basePrice: data.basePrice },
      include: categoryInclude,
    });
    return toAdminCategory(updated);
  }

  // USERS
  static async getUsers() {
    const users = await prisma.user.findMany({
      where: { role: { in: ['CUSTOMER', 'TECHNICIAN'] } },
      include: userInclude,
      orderBy: { createdAt: 'desc' },
    });
    return users.map(toAdminUser);
  }

  static async getUser(id: string) {
    const user = await prisma.user.findUnique({ where: { id }, include: userInclude });
    if (!user || user.role === 'ADMIN') throw { code: 'NOT_FOUND', message: 'User not found' };

    const tech = user.technicianProfile;
    const where = tech ? { technicianId: tech.id } : { customerId: id };
    const [recent, spent, reviewsGiven] = await prisma.$transaction([
      prisma.booking.findMany({
        where,
        orderBy: { scheduledAt: 'desc' },
        take: 3,
        include: {
          repairRequest: { include: { category: true } },
          customer: { select: { name: true } },
          technician: { include: { user: { select: { name: true } } } },
        },
      }),
      prisma.booking.aggregate({ where: { customerId: id, status: { in: ['COMPLETED', 'STOPPED'] } }, _sum: { totalPrice: true } }),
      prisma.review.count({ where: { customerId: id } }),
    ]);

    return {
      ...toAdminUser(user),
      // Customers: completed jobs they paid for and reviews they wrote. Technicians use rating/totalReviews.
      totalSpent: tech ? null : spent._sum.totalPrice ?? 0,
      reviewsGiven: tech ? null : reviewsGiven,
      recentBookings: recent.map(b => ({
        id: b.id,
        categoryName: b.repairRequest.category.name,
        // The other side of the booking: the technician for a customer, the customer for a technician
        counterpartName: tech ? b.customer.name : b.technician.user.name,
        scheduledAt: b.scheduledAt,
        totalPrice: b.totalPrice,
        status: b.status,
        cancelledBy: b.cancelledBy,
      })),
    };
  }

  static async suspendUser(id: string, data: { reason?: string | null; durationMinutes?: number; indefinite?: boolean }) {
    const user = await prisma.user.findUnique({ where: { id }, include: { technicianProfile: true } });
    if (!user || user.role === 'ADMIN') throw { code: 'NOT_FOUND', message: 'User not found' };

    const now = new Date();
    await prisma.$transaction([
      prisma.user.update({
        where: { id },
        data: {
          suspendedAt: now,
          suspendedIndefinitely: !!data.indefinite,
          suspendedUntil: data.indefinite ? null : new Date(now.getTime() + data.durationMinutes! * 60_000),
          suspensionReason: data.reason?.trim() || null,
        },
      }),
      // A suspended technician goes offline, so customers can't be matched with them
      ...(user.technicianProfile
        ? [prisma.technician.update({ where: { id: user.technicianProfile.id }, data: { isAvailable: false } })]
        : []),
    ]);
    return this.getUser(id);
  }

  static async liftSuspension(id: string) {
    const user = await prisma.user.findUnique({ where: { id } });
    if (!user || user.role === 'ADMIN') throw { code: 'NOT_FOUND', message: 'User not found' };
    await prisma.user.update({
      where: { id },
      data: { suspendedAt: null, suspendedUntil: null, suspendedIndefinitely: false, suspensionReason: null },
    });
    return this.getUser(id);
  }

  // PLATFORM
  /**
   * AD1 Platform: counts, plus money that actually came in (paid through Midtrans).
   * GMV = what customers paid for jobs and plans. Revenue = what ServiceScout keeps:
   * the commission on paid jobs (12%) and check visits (8%), boosts, and each plan's price minus what its visits pay technicians.
   */
  static async getPlatform() {
    const [customers, technicians, categories, paidBookings, paidChecks, boosts, plans] = await prisma.$transaction([
      prisma.user.count({ where: { role: 'CUSTOMER' } }),
      prisma.technician.count({ where: { verificationStatus: 'APPROVED' } }),
      prisma.serviceCategory.count(),
      prisma.booking.aggregate({ where: { paymentStatus: 'PAID', status: { not: 'STOPPED' } }, _sum: { totalPrice: true }, _count: { _all: true } }),
      prisma.booking.aggregate({ where: { paymentStatus: 'PAID', status: 'STOPPED' }, _sum: { totalPrice: true }, _count: { _all: true } }),
      prisma.promotion.aggregate({ where: { status: 'PAID' }, _sum: { price: true } }),
      prisma.customerSubscription.findMany({
        where: { status: { in: ['ACTIVE', 'EXPIRED'] } },
        select: { price: true, visits: { select: { payout: true } } },
      }),
    ]);
    const jobs = paidBookings._sum.totalPrice ?? 0;
    const checks = paidChecks._sum.totalPrice ?? 0;
    const planSales = plans.reduce((sum, p) => sum + p.price, 0);
    const commission = Math.round(jobs * COMMISSION_RATE + checks * CHECK_COMMISSION_RATE);
    const boostRevenue = boosts._sum.price ?? 0;
    const planMargin = plans.reduce((sum, p) => sum + p.price - p.visits.reduce((s, v) => s + v.payout, 0), 0);
    return {
      customers, technicians, categories,
      paidJobs: paidBookings._count._all + paidChecks._count._all,
      gmv: jobs + checks + planSales,
      revenueCommission: commission,
      revenueBoosts: boostRevenue,
      revenuePlans: planMargin,
      revenue: commission + boostRevenue + planMargin,
    };
  }
}
