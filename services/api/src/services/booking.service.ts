import { PrismaClient } from '@prisma/client';
const prisma = new PrismaClient();

const SERVICE_FEE_RATE = 0.05; // 5%
// A technician can suggest a new time at most this many times per booking, so the back-and-forth ends
export const MAX_TIME_PROPOSALS = 3;

export const bookingInclude = {
  technician: { include: { user: { select: { id: true, name: true, email: true, phone: true } } } },
  customer: { select: { id: true, name: true, email: true, phone: true } },
  repairRequest: { include: { category: true } },
  review: true,
};

export class BookingService {
  static async create(customerId: string, data: any) {
    const { repairRequestId, technicianId, scheduledAt } = data;

    const repairRequest = await prisma.repairRequest.findUnique({ where: { id: repairRequestId } });
    if (!repairRequest) throw { code: 'NOT_FOUND', message: 'Repair request not found' };
    if (repairRequest.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your request' };
    if (repairRequest.status !== 'PENDING') throw { code: 'BAD_REQUEST', message: 'Request is already matched or cancelled' };

    const technician = await prisma.technician.findUnique({ where: { id: technicianId } });
    if (!technician) throw { code: 'NOT_FOUND', message: 'Technician not found' };
    if (technician.verificationStatus !== 'APPROVED') throw { code: 'BAD_REQUEST', message: 'Technician is not verified' };

    // Same price the customer saw in the matches: the category's custom price, else the base price
    const techService = await prisma.technicianService.findUnique({
      where: { technicianId_categoryId: { technicianId, categoryId: repairRequest.categoryId } },
    });
    if (!techService) throw { code: 'BAD_REQUEST', message: 'Technician does not offer this service' };
    const servicePrice = techService.customPrice ?? technician.basePrice;

    const serviceFee = servicePrice * SERVICE_FEE_RATE;
    const totalPrice = servicePrice + serviceFee;

    try {
      const [booking] = await prisma.$transaction([
        prisma.booking.create({
          data: {
            repairRequestId,
            customerId,
            technicianId,
            scheduledAt: new Date(scheduledAt),
            status: 'PENDING_ACCEPTANCE',
            totalPrice,
            paymentStatus: 'PENDING',
          },
          include: bookingInclude
        }),
        prisma.repairRequest.update({
          where: { id: repairRequestId },
          data: { status: 'MATCHED' }
        }),
      ]);
      return booking;
    } catch (error) {
      console.error('Prisma Error in BookingService.create:', error);
      throw error;
    }
  }

  static async getByCustomer(customerId: string) {
    return prisma.booking.findMany({
      where: { customerId },
      orderBy: { createdAt: 'desc' },
      include: bookingInclude
    });
  }

  static async getById(id: string) {
    return prisma.booking.findUnique({
      where: { id },
      include: bookingInclude
    });
  }

  static async cancel(customerId: string, bookingId: string, reason?: string | null) {
    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (!['PENDING_ACCEPTANCE', 'RESCHEDULE_PROPOSED'].includes(booking.status)) {
      throw { code: 'BAD_REQUEST', message: 'Booking cannot be cancelled at this stage' };
    }

    // Reopen the request so the customer can book someone else or cancel it
    const [updated] = await prisma.$transaction([
      prisma.booking.update({
        where: { id: bookingId },
        data: { status: 'CANCELLED', cancelledBy: 'CUSTOMER', cancelReason: reason?.trim() || null },
        include: bookingInclude
      }),
      prisma.repairRequest.update({
        where: { id: booking.repairRequestId },
        data: { status: 'PENDING' }
      })
    ]);
    return updated;
  }

  // TECHNICIAN ACTIONS
  static async accept(userId: string, bookingId: string) {
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'FORBIDDEN', message: 'Not a technician' };

    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.technicianId !== tech.id) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'PENDING_ACCEPTANCE') throw { code: 'BAD_REQUEST', message: 'Booking is not awaiting acceptance' };

    return prisma.booking.update({
      where: { id: bookingId },
      data: { status: 'SCHEDULED' },
      include: bookingInclude
    });
  }

  static async decline(userId: string, bookingId: string) {
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'FORBIDDEN', message: 'Not a technician' };

    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.technicianId !== tech.id) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'PENDING_ACCEPTANCE') throw { code: 'BAD_REQUEST', message: 'Booking is not awaiting acceptance' };

    const [updated] = await prisma.$transaction([
      prisma.booking.update({
        where: { id: bookingId },
        data: { status: 'CANCELLED', cancelledBy: 'TECHNICIAN' },
        include: bookingInclude
      }),
      prisma.repairRequest.update({
        where: { id: booking.repairRequestId },
        data: { status: 'PENDING' }
      })
    ]);
    return updated;
  }

  static async proposeTime(userId: string, bookingId: string, proposedAt: string) {
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'FORBIDDEN', message: 'Not a technician' };

    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.technicianId !== tech.id) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'PENDING_ACCEPTANCE') throw { code: 'BAD_REQUEST', message: 'Booking is not awaiting acceptance' };
    if (booking.proposalCount >= MAX_TIME_PROPOSALS) {
      throw { code: 'BAD_REQUEST', message: `You've used all ${MAX_TIME_PROPOSALS} time proposals. Accept the customer's time or decline.` };
    }

    return prisma.booking.update({
      where: { id: bookingId },
      data: {
        status: 'RESCHEDULE_PROPOSED',
        proposedAt: new Date(proposedAt),
        proposedBy: userId,
        proposalCount: { increment: 1 }
      },
      include: bookingInclude
    });
  }

  static async start(userId: string, bookingId: string) {
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'FORBIDDEN', message: 'Not a technician' };

    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.technicianId !== tech.id) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'SCHEDULED') throw { code: 'BAD_REQUEST', message: 'Booking is not scheduled' };

    return prisma.booking.update({
      where: { id: bookingId },
      data: { status: 'IN_PROGRESS' },
      include: bookingInclude
    });
  }

  static async complete(userId: string, bookingId: string) {
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'FORBIDDEN', message: 'Not a technician' };

    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.technicianId !== tech.id) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'IN_PROGRESS') throw { code: 'BAD_REQUEST', message: 'Booking is not in progress' };

    return prisma.booking.update({
      where: { id: bookingId },
      data: { status: 'COMPLETED' },
      include: bookingInclude
    });
  }

  // CUSTOMER ACTIONS
  static async createReview(customerId: string, bookingId: string, data: { rating: number; comment?: string | null }) {
    const booking = await prisma.booking.findUnique({ where: { id: bookingId }, include: { review: true } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'COMPLETED') throw { code: 'BAD_REQUEST', message: 'Only completed jobs can be reviewed' };
    if (booking.review) throw { code: 'CONFLICT', message: 'You already reviewed this job' };

    return prisma.$transaction(async (tx) => {
      const review = await tx.review.create({
        data: {
          bookingId,
          customerId,
          technicianId: booking.technicianId,
          rating: data.rating,
          comment: data.comment?.trim() || null,
        },
      });
      // The technician's rating and review count always come from their actual reviews
      const stats = await tx.review.aggregate({
        where: { technicianId: booking.technicianId },
        _avg: { rating: true },
        _count: { _all: true },
      });
      await tx.technician.update({
        where: { id: booking.technicianId },
        data: { rating: stats._avg.rating ?? 0, totalReviews: stats._count._all },
      });
      return review;
    });
  }

  static async acceptProposal(customerId: string, bookingId: string) {
    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'RESCHEDULE_PROPOSED') throw { code: 'BAD_REQUEST', message: 'No proposal to accept' };
    if (!booking.proposedAt) throw { code: 'BAD_REQUEST', message: 'No proposed time set' };

    return prisma.booking.update({
      where: { id: bookingId },
      data: {
        scheduledAt: booking.proposedAt,
        proposedAt: null,
        proposedBy: null,
        status: 'SCHEDULED'
      },
      include: bookingInclude
    });
  }

  static async rejectProposal(customerId: string, bookingId: string) {
    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'RESCHEDULE_PROPOSED') throw { code: 'BAD_REQUEST', message: 'No proposal to reject' };

    return prisma.booking.update({
      where: { id: bookingId },
      data: {
        proposedAt: null,
        proposedBy: null,
        status: 'PENDING_ACCEPTANCE'
      },
      include: bookingInclude
    });
  }
}
