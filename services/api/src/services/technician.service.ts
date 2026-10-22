import { PrismaClient } from '@prisma/client';
import { FavoriteService } from './favorite.service';
import { SERVICE_FEE_RATE } from './booking.service';

/** What the technician keeps: the customer total without the platform's 5% fee. */
const technicianShare = (totalPrice: number) => Math.round(totalPrice / (1 + SERVICE_FEE_RATE));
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
        user: { select: { id: true, name: true } },
        services: { include: { category: true } }
      }
    });
    if (!tech || tech.verificationStatus !== 'APPROVED') {
      throw { code: 'NOT_FOUND', message: 'Technician not found' };
    }
    const isFavorite = viewerId ? await FavoriteService.isFavorite(viewerId, id) : false;
    return { ...tech, isFavorite };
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
        user: { select: { id: true, name: true, email: true, phone: true } },
        services: { include: { category: true } }
      }
    });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician profile not found' };
    return tech;
  }

  static async updateProfile(userId: string, data: any) {
    const tech = await this.findOrCreateByUser(userId);

    const { bio, serviceAreas, basePrice, categoryIds, latitude, longitude } = data;

    // Update base fields
    const updated = await prisma.technician.update({
      where: { id: tech.id },
      data: {
        ...(bio !== undefined && { bio }),
        ...(serviceAreas !== undefined && { serviceAreas }),
        ...(basePrice !== undefined && { basePrice }),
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

    return this.getProfile(userId);
  }

  static async updateAvailability(userId: string, isAvailable: boolean) {
    const tech = await this.findOrCreateByUser(userId);

    return prisma.technician.update({
      where: { id: tech.id },
      data: { isAvailable },
      include: {
        user: { select: { id: true, name: true, email: true, phone: true } },
        services: { include: { category: true } }
      }
    });
  }

  static async getBookings(userId: string) {
    const tech = await this.findOrCreateByUser(userId);

    return prisma.booking.findMany({
      where: { technicianId: tech.id },
      orderBy: { scheduledAt: 'desc' },
      include: {
        customer: { select: { id: true, name: true, email: true, phone: true } },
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
        customer: { select: { id: true, name: true, email: true, phone: true } },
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
        review: { select: { rating: true } }
      },
      orderBy: { updatedAt: 'desc' }
    });

    const total = completedBookings.reduce((sum, b) => sum + technicianShare(b.totalPrice), 0);
    
    const now = new Date();
    const firstDayOfMonth = new Date(now.getFullYear(), now.getMonth(), 1);
    
    const thisMonthBookings = completedBookings.filter(b => new Date(b.updatedAt) >= firstDayOfMonth);
    const thisMonth = thisMonthBookings.reduce((sum, b) => sum + technicianShare(b.totalPrice), 0);

    const bookingsList = completedBookings.map(b => ({
      id: b.id,
      completedAt: b.updatedAt.toISOString(),
      totalPrice: b.totalPrice,
      earned: technicianShare(b.totalPrice),
      checkVisit: b.status === 'STOPPED',
      customerName: b.customer.name,
      categoryName: b.repairRequest.category.name,
      rating: b.review?.rating ?? null
    }));

    return {
      total,
      thisMonth,
      completedCount: completedBookings.length,
      bookings: bookingsList
    };
  }
}
