import { PrismaClient } from '@prisma/client';
import { haversineDistance } from '../utils/haversine';
import { PushService } from './push.service';
import { WIDEN_RADIUS_KM } from './repairRequest.service';

const prisma = new PrismaClient();

/** C4 "Notify me when one is free": one push when a technician who can take the request comes online. */
export class WatchService {
  static async watch(customerId: string, requestId: string) {
    const request = await prisma.repairRequest.findUnique({ where: { id: requestId } });
    if (!request || request.customerId !== customerId) throw { code: 'NOT_FOUND', message: 'Request not found' };
    if (request.status !== 'PENDING') throw { code: 'BAD_REQUEST', message: 'This request already has a technician' };
    await prisma.requestWatch.upsert({ where: { requestId }, create: { requestId }, update: {} });
    return { watching: true };
  }

  /** Call when a technician may have become bookable: went online, was approved, or moved. Never throws. */
  static async technicianAvailable(technicianId: string) {
    if (!PushService.enabled) return;
    try {
      const tech = await prisma.technician.findUnique({
        where: { id: technicianId },
        include: { user: { select: { name: true } }, services: { select: { categoryId: true } } },
      });
      if (!tech || !tech.isAvailable || tech.verificationStatus !== 'APPROVED' || tech.latitude == null || tech.longitude == null) return;
      // A request that found someone in the meantime needs no alert any more
      await prisma.requestWatch.deleteMany({ where: { request: { status: { not: 'PENDING' } } } });
      const watches = await prisma.requestWatch.findMany({
        where: { request: { categoryId: { in: tech.services.map(s => s.categoryId) } } },
        include: {
          request: {
            include: {
              category: { select: { name: true } },
              bookings: { where: { technicianId, status: 'CANCELLED', cancelledBy: 'TECHNICIAN' }, select: { id: true } },
            },
          },
        },
      });
      for (const w of watches) {
        const r = w.request;
        if (r.bookings.length > 0 || haversineDistance(r.latitude, r.longitude, tech.latitude, tech.longitude) > WIDEN_RADIUS_KM) continue;
        const { count } = await prisma.requestWatch.deleteMany({ where: { id: w.id } });
        if (count === 0) continue;
        await PushService.toUser(r.customerId, {
          id: w.id, type: 'TECHNICIAN_AVAILABLE', audience: 'CUSTOMER', actorRole: 'TECHNICIAN', createdAt: new Date().toISOString(),
          requestId: r.id, categoryName: r.category.name, name: tech.user.name,
        });
      }
    } catch (e) {
      console.error('[push] could not check watched requests', e instanceof Error ? e.message : e);
    }
  }
}
