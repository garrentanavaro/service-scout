import { PrismaClient } from '@prisma/client';
const prisma = new PrismaClient();

const SERVICE_FEE_RATE = 0.05; // 5%

export class BookingService {
  static async create(customerId: string, data: any) {
    const { repairRequestId, technicianId, scheduledAt } = data;

    // Validate the repair request belongs to the customer
    const repairRequest = await prisma.repairRequest.findUnique({
      where: { id: repairRequestId }
    });
    if (!repairRequest) throw { code: 'NOT_FOUND', message: 'Repair request not found' };
    if (repairRequest.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your request' };
    if (repairRequest.status !== 'PENDING') throw { code: 'BAD_REQUEST', message: 'Request is already matched or cancelled' };

    // Get technician for pricing
    const technician = await prisma.technician.findUnique({
      where: { id: technicianId },
      include: { user: { select: { id: true, name: true, email: true, phone: true } } }
    });
    if (!technician) throw { code: 'NOT_FOUND', message: 'Technician not found' };

    const serviceFee = technician.basePrice * SERVICE_FEE_RATE;
    const totalPrice = technician.basePrice + serviceFee;

    // Create booking and update request status in a transaction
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
          include: {
            technician: { include: { user: { select: { id: true, name: true, email: true, phone: true } } } },
            repairRequest: { include: { category: true } },
          }
        }),
        prisma.repairRequest.update({
          where: { id: repairRequestId },
          data: { status: 'MATCHED' }
        }),
      ]);
      return booking;
    } catch (error) {
      console.error('Prisma Error in BookingService.create:', error);
      throw error; // Rethrow to be caught by controller/middleware
    }
  }

  static async getByCustomer(customerId: string) {
    return prisma.booking.findMany({
      where: { customerId },
      orderBy: { createdAt: 'desc' },
      include: {
        technician: { include: { user: { select: { id: true, name: true, email: true, phone: true } } } },
        repairRequest: { include: { category: true } },
      }
    });
  }

  static async getById(id: string) {
    return prisma.booking.findUnique({
      where: { id },
      include: {
        technician: { include: { user: { select: { id: true, name: true, email: true, phone: true } } } },
        repairRequest: { include: { category: true } },
        customer: { select: { id: true, name: true, email: true } },
      }
    });
  }
}
