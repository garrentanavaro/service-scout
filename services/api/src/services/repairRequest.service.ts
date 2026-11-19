import { PrismaClient } from '@prisma/client';
import { haversineDistance } from '../utils/haversine';
import { FavoriteService } from './favorite.service';
import { PricingService } from './pricing.service';
import { PromotionService } from './promotion.service';
const prisma = new PrismaClient();

// Matching looks this far from the request; the customer can widen it once (C4 "Widen to 25 km")
export const MATCH_RADIUS_KM = 10;
export const WIDEN_RADIUS_KM = 25;

export class RepairRequestService {
  static async create(customerId: string, data: any) {
    return prisma.repairRequest.create({
      data: {
        customerId,
        categoryId: data.categoryId,
        address: data.address?.trim() || null,
        addressNote: data.addressNote?.trim() || null,
        description: data.description,
        photoUrl: data.photoUrl,
        latitude: data.latitude,
        longitude: data.longitude,
        status: 'PENDING',
      },
      include: { category: true },
    });
  }

  static async getByCustomer(customerId: string) {
    return prisma.repairRequest.findMany({
      where: { customerId },
      orderBy: { createdAt: 'desc' },
      include: { 
        category: true,
        bookings: {
          include: {
            technician: { include: { user: { select: { id: true, name: true, email: true, phone: true, avatarUrl: true } } } },
            review: true,
            events: { orderBy: { createdAt: 'asc' } },
            photos: { orderBy: { createdAt: 'asc' } },
            extraCharges: { orderBy: { createdAt: 'asc' } },
            payment: true,
          },
          orderBy: { createdAt: 'desc' }
        }
      },
    });
  }

  static async getById(id: string) {
    return prisma.repairRequest.findUnique({
      where: { id },
      include: {
        category: true,
        customer: { select: { id: true, name: true, email: true } },
        bookings: {
          include: {
            technician: { include: { user: { select: { id: true, name: true, email: true, phone: true, avatarUrl: true } } } },
            review: true,
            events: { orderBy: { createdAt: 'asc' } },
            photos: { orderBy: { createdAt: 'asc' } },
            extraCharges: { orderBy: { createdAt: 'asc' } },
            payment: true,
          },
          orderBy: { createdAt: 'desc' }
        },
      },
    });
  }

  static async cancel(id: string, customerId: string) {
    const request = await prisma.repairRequest.findUnique({ where: { id } });
    if (!request) throw { code: 'NOT_FOUND', message: 'Repair request not found' };
    if (request.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your request' };
    if (request.status !== 'PENDING') throw { code: 'BAD_REQUEST', message: 'Only PENDING requests can be cancelled' };
    return prisma.repairRequest.update({ where: { id }, data: { status: 'CANCELLED' } });
  }

  /** Technicians within [radiusKm] of the request (MATCH_RADIUS_KM by default, WIDEN_RADIUS_KM at most). */
  static async getMatches(id: string, customerId: string, radiusKm: number = MATCH_RADIUS_KM) {
    const request = await prisma.repairRequest.findUnique({
      where: { id },
      include: {
        category: true,
        bookings: { where: { status: 'CANCELLED', cancelledBy: 'TECHNICIAN' }, select: { technicianId: true } },
      },
    });
    if (!request) throw { code: 'NOT_FOUND', message: 'Repair request not found' };
    if (request.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your request' };

    // Technicians who already declined this request aren't suggested again
    const declinedBy = new Set(request.bookings.map(b => b.technicianId));
    const favorites = await FavoriteService.idsFor(customerId);

    // Find approved, available technicians who handle this category
    const technicianServices = await prisma.technicianService.findMany({
      where: { categoryId: request.categoryId },
      include: {
        technician: {
          include: {
            user: { select: { id: true, name: true, avatarUrl: true } },
            services: { include: { category: true } },
          }
        }
      }
    });

    const eligible = technicianServices
      .map(ts => ts.technician)
      .filter(t =>
        !declinedBy.has(t.id) &&
        t.verificationStatus === 'APPROVED' &&
        t.isAvailable &&
        t.latitude !== null &&
        t.longitude !== null
      );

    // Remove duplicates (technician may appear multiple times)
    const unique = Array.from(new Map(eligible.map(t => [t.id, t])).values());

    const ids = unique.map(t => t.id);
    const [settings, jobs, promoted, verified] = await Promise.all([
      PricingService.settings(),
      PricingService.completedJobs(ids),
      PromotionService.promotedIds(ids),
      PromotionService.verifiedIds(ids),
    ]);

    // Calculate distance and build result
    const results = unique.map(t => {
      const distance = haversineDistance(
        request.latitude, request.longitude,
        t.latitude!, t.longitude!
      );

      // The category's standard price with this technician's adjustments (certified, top rated, new)
      const pricing = PricingService.priceFor(request.category.basePrice, { ...t, completedJobs: jobs.get(t.id) ?? 0 }, settings);

      return {
        id: t.id,
        userId: t.userId,
        name: t.user.name,
        bio: t.bio,
        rating: t.rating,
        totalReviews: t.totalReviews,
        basePrice: pricing.finalPrice,
        pricing,
        isCertified: t.isCertified,
        isPromoted: promoted.has(t.id),
        isVerified: verified.has(t.id),
        distanceKm: distance,
        serviceCategories: t.services.map(s => s.category.name),
        avatarUrl: t.user.avatarUrl,
        isFavorite: favorites.has(t.id),
      };
    }).filter(m => m.distanceKm <= radiusKm);

    // Saved technicians first, then rating desc; a running boost only breaks ties, then distance asc. Top 3.
    return results
      .sort((a, b) => Number(b.isFavorite) - Number(a.isFavorite) || b.rating - a.rating
        || Number(b.isPromoted) - Number(a.isPromoted) || a.distanceKm - b.distanceKm)
      .slice(0, 3);
  }
}
