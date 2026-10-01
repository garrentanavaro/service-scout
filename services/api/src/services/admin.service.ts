import { PrismaClient, VerificationStatus } from '@prisma/client';
import { bookingInclude } from './booking.service';
const prisma = new PrismaClient();

const technicianInclude = {
  user: { select: { id: true, name: true, email: true, phone: true } },
  services: { include: { category: true } },
  _count: { select: { bookings: { where: { status: 'COMPLETED' as const } } } },
};

// Flattens a technician row into what the admin screens show
function toAdminTechnician(t: any) {
  return {
    id: t.id,
    userId: t.userId,
    name: t.user.name,
    email: t.user.email,
    phone: t.user.phone,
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
    services: t.services.map((s: any) => ({ category: s.category, price: s.customPrice ?? t.basePrice })),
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
    return technicians.map(toAdminTechnician);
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
    return toAdminTechnician(updated);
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
    if (!['PENDING_ACCEPTANCE', 'RESCHEDULE_PROPOSED', 'SCHEDULED'].includes(booking.status)) {
      throw { code: 'BAD_REQUEST', message: 'Booking cannot be cancelled at this stage' };
    }

    // Same as a customer cancel: the request reopens so the customer can book someone else
    const [updated] = await prisma.$transaction([
      prisma.booking.update({
        where: { id: bookingId },
        data: { status: 'CANCELLED', cancelledBy: 'ADMIN' },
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

  // PLATFORM
  static async getPlatform() {
    const [customers, technicians, categories] = await prisma.$transaction([
      prisma.user.count({ where: { role: 'CUSTOMER' } }),
      prisma.technician.count({ where: { verificationStatus: 'APPROVED' } }),
      prisma.serviceCategory.count(),
    ]);
    return { customers, technicians, categories };
  }
}
