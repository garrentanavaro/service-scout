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

  static async getProfile(userId: string) {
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
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician profile not found' };

    const { bio, serviceAreas, basePrice, categoryIds } = data;

    // Update base fields
    const updated = await prisma.technician.update({
      where: { id: tech.id },
      data: {
        ...(bio !== undefined && { bio }),
        ...(serviceAreas !== undefined && { serviceAreas }),
        ...(basePrice !== undefined && { basePrice })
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
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician profile not found' };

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
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician profile not found' };

    return prisma.booking.findMany({
      where: { technicianId: tech.id },
      orderBy: { scheduledAt: 'desc' },
      include: {
        customer: { select: { id: true, name: true, email: true, phone: true } },
        repairRequest: { include: { category: true } }
      }
    });
  }

  static async getBookingById(userId: string, bookingId: string) {
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician profile not found' };

    const booking = await prisma.booking.findUnique({
      where: { id: bookingId },
      include: {
        customer: { select: { id: true, name: true, email: true, phone: true } },
        repairRequest: { include: { category: true } }
      }
    });

    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.technicianId !== tech.id) throw { code: 'FORBIDDEN', message: 'Not your booking' };

    return booking;
  }

  static async getEarnings(userId: string) {
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician profile not found' };

    const completedBookings = await prisma.booking.findMany({
      where: { technicianId: tech.id, status: 'COMPLETED' },
      include: {
        customer: { select: { name: true } },
        repairRequest: { include: { category: true } }
      },
      orderBy: { updatedAt: 'desc' }
    });

    const total = completedBookings.reduce((sum, b) => sum + b.totalPrice, 0);
    
    const now = new Date();
    const firstDayOfMonth = new Date(now.getFullYear(), now.getMonth(), 1);
    
    const thisMonthBookings = completedBookings.filter(b => new Date(b.updatedAt) >= firstDayOfMonth);
    const thisMonth = thisMonthBookings.reduce((sum, b) => sum + b.totalPrice, 0);

    const bookingsList = completedBookings.map(b => ({
      id: b.id,
      completedAt: b.updatedAt.toISOString(),
      totalPrice: b.totalPrice,
      customerName: b.customer.name,
      categoryName: b.repairRequest.category.name
    }));

    return {
      total,
      thisMonth,
      completedCount: completedBookings.length,
      bookings: bookingsList
    };
  }
}
