import { PrismaClient } from '@prisma/client';
const prisma = new PrismaClient();

export const SERVICE_FEE_RATE = 0.05; // 5%, also charged on approved extras
// What the customer pays (before the fee) when they decline a required extra charge and the job stops
export const CHECK_FEE = 50_000;
// A technician can suggest a new time at most this many times per booking, so the back-and-forth ends
export const MAX_TIME_PROPOSALS = 3;

export const bookingInclude = {
  technician: { include: { user: { select: { id: true, name: true, email: true, phone: true } } } },
  customer: { select: { id: true, name: true, email: true, phone: true } },
  repairRequest: { include: { category: true } },
  review: true,
  events: { orderBy: { createdAt: 'asc' as const } },
  photos: { orderBy: { createdAt: 'asc' as const } },
  extraCharges: { orderBy: { createdAt: 'asc' as const } },
  payment: true,
};

/** Customer total: the service plus approved extras, with the 5% fee on top. Rounded to whole rupiah. */
const totalWithFee = (beforeFee: number) => Math.round(beforeFee * (1 + SERVICE_FEE_RATE));

/** Nested write that records a status change in the booking's history. */
const logEvent = (type: string, actorRole: 'CUSTOMER' | 'TECHNICIAN' | 'ADMIN') => ({ create: { type, actorRole } });

// The technician's live location is only shared while they are on the way
const clearLocation = { techLatitude: null, techLongitude: null, techLocationAt: null };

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
            servicePrice,
            totalPrice,
            paymentStatus: 'PENDING',
            events: logEvent('BOOKED', 'CUSTOMER'),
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
        data: { status: 'CANCELLED', cancelledBy: 'CUSTOMER', cancelReason: reason?.trim() || null, events: logEvent('CANCELLED', 'CUSTOMER') },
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
      data: { status: 'SCHEDULED', events: logEvent('ACCEPTED', 'TECHNICIAN') },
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
        data: { status: 'CANCELLED', cancelledBy: 'TECHNICIAN', events: logEvent('DECLINED', 'TECHNICIAN') },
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
        proposalCount: { increment: 1 },
        events: logEvent('TIME_PROPOSED', 'TECHNICIAN'),
      },
      include: bookingInclude
    });
  }

  /** Loads a booking and checks it belongs to this technician. */
  private static async techBooking(userId: string, bookingId: string) {
    const tech = await prisma.technician.findUnique({ where: { userId } });
    if (!tech) throw { code: 'FORBIDDEN', message: 'Not a technician' };
    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.technicianId !== tech.id) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    return booking;
  }

  /** The technician leaves for the customer. Their location (if sent) starts the live map. */
  static async onTheWay(userId: string, bookingId: string, location?: { latitude?: number | null; longitude?: number | null }) {
    const booking = await this.techBooking(userId, bookingId);
    if (booking.status !== 'SCHEDULED') throw { code: 'BAD_REQUEST', message: 'Booking is not scheduled' };
    const hasLocation = location?.latitude != null && location?.longitude != null;
    return prisma.booking.update({
      where: { id: bookingId },
      data: {
        status: 'ON_THE_WAY',
        events: logEvent('ON_THE_WAY', 'TECHNICIAN'),
        ...(hasLocation && { techLatitude: location!.latitude, techLongitude: location!.longitude, techLocationAt: new Date() }),
      },
      include: bookingInclude
    });
  }

  /** Called every few seconds by the technician's phone while on the way. */
  static async updateLocation(userId: string, bookingId: string, latitude: number, longitude: number) {
    const booking = await this.techBooking(userId, bookingId);
    if (booking.status !== 'ON_THE_WAY') throw { code: 'BAD_REQUEST', message: 'Location is only shared while on the way' };
    const updated = await prisma.booking.update({
      where: { id: bookingId },
      data: { techLatitude: latitude, techLongitude: longitude, techLocationAt: new Date() },
    });
    return { status: updated.status, latitude: updated.techLatitude, longitude: updated.techLongitude, updatedAt: updated.techLocationAt };
  }

  /** The customer's live map polls this; the technician can read it too. */
  static async getLocation(user: { id: string; role: string }, bookingId: string) {
    const booking = await prisma.booking.findUnique({ where: { id: bookingId }, include: { technician: { select: { userId: true } } } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.customerId !== user.id && booking.technician.userId !== user.id) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    return { status: booking.status, latitude: booking.techLatitude, longitude: booking.techLongitude, updatedAt: booking.techLocationAt };
  }

  static async start(userId: string, bookingId: string) {
    const booking = await this.techBooking(userId, bookingId);
    // Usually after "On the way", but a technician who is already there can start straight away
    if (!['SCHEDULED', 'ON_THE_WAY'].includes(booking.status)) throw { code: 'BAD_REQUEST', message: 'Booking is not scheduled' };

    return prisma.booking.update({
      where: { id: bookingId },
      data: { status: 'IN_PROGRESS', ...clearLocation, events: logEvent('STARTED', 'TECHNICIAN') },
      include: bookingInclude
    });
  }

  /** Finishes the job with an optional report: what was done, a note and before/after photos. */
  static async complete(
    userId: string,
    bookingId: string,
    report: { work?: string[]; note?: string | null; photos?: { url: string; label?: 'BEFORE' | 'AFTER' | null }[] } = {},
  ) {
    const booking = await this.techBooking(userId, bookingId);
    if (booking.status !== 'IN_PROGRESS') throw { code: 'BAD_REQUEST', message: 'Booking is not in progress' };
    const waiting = await prisma.extraCharge.count({ where: { bookingId, status: 'PENDING' } });
    if (waiting > 0) throw { code: 'BAD_REQUEST', message: 'Wait for the customer to answer the extra charge first' };

    return prisma.booking.update({
      where: { id: bookingId },
      data: {
        status: 'COMPLETED',
        completionWork: (report.work ?? []).map(w => w.trim()).filter(Boolean),
        completionNote: report.note?.trim() || null,
        photos: { create: (report.photos ?? []).map(p => ({ url: p.url, label: p.label ?? null })) },
        events: logEvent('COMPLETED', 'TECHNICIAN'),
      },
      include: bookingInclude
    });
  }

  /**
   * Technician adds a part or extra work while the job is in progress. One request waits at a time,
   * and the job can't be completed until the customer answers it.
   */
  static async addExtraCharge(
    userId: string,
    bookingId: string,
    data: { item: string; amount: number; required: boolean; note?: string | null },
  ) {
    const booking = await this.techBooking(userId, bookingId);
    if (booking.status !== 'IN_PROGRESS') throw { code: 'BAD_REQUEST', message: 'Extra charges can only be added while the job is in progress' };
    const waiting = await prisma.extraCharge.count({ where: { bookingId, status: 'PENDING' } });
    if (waiting > 0) throw { code: 'BAD_REQUEST', message: 'The customer still has an extra charge to answer' };

    return prisma.booking.update({
      where: { id: bookingId },
      data: {
        extraCharges: {
          create: { item: data.item.trim(), amount: data.amount, required: data.required, note: data.note?.trim() || null },
        },
        events: logEvent('EXTRA_REQUESTED', 'TECHNICIAN'),
      },
      include: bookingInclude,
    });
  }

  /** Technician closes a stopped job as a check visit; it then leaves their active jobs. */
  static async closeCheckVisit(userId: string, bookingId: string) {
    const booking = await this.techBooking(userId, bookingId);
    if (booking.status !== 'STOPPED') throw { code: 'BAD_REQUEST', message: 'Only a stopped job can be closed as a check visit' };
    const closed = await prisma.bookingEvent.count({ where: { bookingId, type: 'CHECK_CLOSED' } });
    if (closed > 0) throw { code: 'BAD_REQUEST', message: 'This check visit is already closed' };

    return prisma.booking.update({
      where: { id: bookingId },
      data: { events: logEvent('CHECK_CLOSED', 'TECHNICIAN') },
      include: bookingInclude,
    });
  }

  // CUSTOMER ACTIONS
  /**
   * Demo payment: once the job is completed (or stopped at the check), the customer picks a method
   * and the booking is PAID right away for its current total. No real money moves.
   */
  static async pay(customerId: string, bookingId: string, method: 'QRIS' | 'EWALLET' | 'TRANSFER' | 'CASH') {
    const booking = await prisma.booking.findUnique({ where: { id: bookingId } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'COMPLETED' && booking.status !== 'STOPPED') {
      throw { code: 'BAD_REQUEST', message: 'You can pay once the job is done' };
    }
    if (booking.paymentStatus === 'PAID') throw { code: 'CONFLICT', message: 'This booking is already paid' };

    return prisma.booking.update({
      where: { id: bookingId },
      data: {
        paymentStatus: 'PAID',
        payment: { create: { method, amount: booking.totalPrice } },
        events: logEvent('PAID', 'CUSTOMER'),
      },
      include: bookingInclude,
    });
  }

  private static async pendingCharge(customerId: string, bookingId: string, chargeId: string) {
    const booking = await prisma.booking.findUnique({ where: { id: bookingId }, include: { extraCharges: true } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'IN_PROGRESS') throw { code: 'BAD_REQUEST', message: 'Booking is not in progress' };
    const charge = booking.extraCharges.find(c => c.id === chargeId);
    if (!charge) throw { code: 'NOT_FOUND', message: 'Extra charge not found' };
    if (charge.status !== 'PENDING') throw { code: 'BAD_REQUEST', message: 'This extra charge was already answered' };
    return { booking, charge };
  }

  /** Customer approves: the total becomes (service + approved extras) × 1.05. */
  static async approveExtraCharge(customerId: string, bookingId: string, chargeId: string) {
    const { booking, charge } = await this.pendingCharge(customerId, bookingId, chargeId);
    const approvedBefore = booking.extraCharges.filter(c => c.status === 'APPROVED').reduce((sum, c) => sum + c.amount, 0);

    return prisma.booking.update({
      where: { id: bookingId },
      data: {
        totalPrice: totalWithFee(booking.servicePrice + approvedBefore + charge.amount),
        extraCharges: { update: { where: { id: chargeId }, data: { status: 'APPROVED', decidedAt: new Date() } } },
        events: logEvent('EXTRA_APPROVED', 'CUSTOMER'),
      },
      include: bookingInclude,
    });
  }

  /**
   * Customer declines. An optional charge just drops off. A required one stops the job:
   * the booking becomes STOPPED and the customer only pays the check fee × 1.05.
   */
  static async declineExtraCharge(customerId: string, bookingId: string, chargeId: string) {
    const { charge } = await this.pendingCharge(customerId, bookingId, chargeId);
    const decided = { status: 'DECLINED' as const, decidedAt: new Date() };

    if (!charge.required) {
      return prisma.booking.update({
        where: { id: bookingId },
        data: {
          extraCharges: { update: { where: { id: chargeId }, data: decided } },
          events: logEvent('EXTRA_DECLINED', 'CUSTOMER'),
        },
        include: bookingInclude,
      });
    }
    return prisma.booking.update({
      where: { id: bookingId },
      data: {
        status: 'STOPPED',
        totalPrice: totalWithFee(CHECK_FEE),
        extraCharges: { update: { where: { id: chargeId }, data: decided } },
        events: { create: [{ type: 'EXTRA_DECLINED', actorRole: 'CUSTOMER' }, { type: 'STOPPED', actorRole: 'CUSTOMER' }] },
      },
      include: bookingInclude,
    });
  }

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
        status: 'SCHEDULED',
        events: logEvent('PROPOSAL_ACCEPTED', 'CUSTOMER'),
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
        status: 'PENDING_ACCEPTANCE',
        events: logEvent('PROPOSAL_REJECTED', 'CUSTOMER'),
      },
      include: bookingInclude
    });
  }
}
