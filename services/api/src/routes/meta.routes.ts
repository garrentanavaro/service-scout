import { Router } from 'express';
import { PrismaClient } from '@prisma/client';
import { authMiddleware } from '../middleware/auth.middleware';
import { roleMiddleware } from '../middleware/role.middleware';
import { COMMISSION_RATE, CHECK_COMMISSION_RATE, CHECK_FEE, MAX_TIME_PROPOSALS } from '../services/booking.service';
import { PLAN_MIN_RATING } from '../services/subscription.service';
import { MATCH_RADIUS_KM, WIDEN_RADIUS_KM } from '../services/repairRequest.service';

const prisma = new PrismaClient();

/**
 * Business rules the app shows in prices and labels. The app loads them on start, so changing a
 * value here changes the app without a new release (it keeps its own copy only as a fallback).
 */
export const configRoutes = Router();

// Where the map starts when the phone has no location yet: the service area (central Jakarta)
export const DEFAULT_LOCATION = { latitude: -6.2088, longitude: 106.8456, label: 'Jakarta' };

configRoutes.get('/', (_req, res) => {
  res.json({
    commissionRate: COMMISSION_RATE,
    checkCommissionRate: CHECK_COMMISSION_RATE,
    checkFee: CHECK_FEE,
    maxTimeProposals: MAX_TIME_PROPOSALS,
    planMinRating: PLAN_MIN_RATING,
    matchRadiusKm: MATCH_RADIUS_KM,
    widenRadiusKm: WIDEN_RADIUS_KM,
    defaultLocation: DEFAULT_LOCATION,
    // Help screen contacts; the app hides a button whose contact isn't set
    support: {
      whatsapp: process.env.SUPPORT_WHATSAPP?.replace(/\D/g, '') || null,
      email: process.env.SUPPORT_EMAIL?.trim() || null,
    },
  });
});

// What the other side did on your bookings and plan visits, newest first (C10 / technician bell).
// Built from their histories, so nothing extra is stored; "unread" is tracked on the phone.
const FOR_CUSTOMER = ['ACCEPTED', 'DECLINED', 'TIME_PROPOSED', 'ON_THE_WAY', 'STARTED', 'EXTRA_REQUESTED', 'COMPLETED', 'CHECK_CLOSED', 'CANCELLED'];
const FOR_TECHNICIAN = ['BOOKED', 'CANCELLED', 'PROPOSAL_ACCEPTED', 'PROPOSAL_REJECTED', 'EXTRA_APPROVED', 'EXTRA_DECLINED', 'PAID'];
// Plan visits: the technician's answers and visits for the customer, new-time requests for the technician.
// They reach the app as PLAN_<type> (PLAN_RESCHEDULE_REQUESTED, PLAN_STARTED...).
const PLAN_FOR_CUSTOMER = ['RESCHEDULE_ACCEPTED', 'RESCHEDULE_DECLINED', 'STARTED', 'COMPLETED'];
const PLAN_FOR_TECHNICIAN = ['RESCHEDULE_REQUESTED'];
const WINDOW_DAYS = 60;
const LIMIT = 50;

export const notificationRoutes = Router();
notificationRoutes.get('/', authMiddleware, roleMiddleware(['CUSTOMER', 'TECHNICIAN']), async (req, res, next) => {
  try {
    const isCustomer = req.user.role === 'CUSTOMER';
    const tech = isCustomer ? null : await prisma.technician.findUnique({ where: { userId: req.user.id }, select: { id: true } });
    if (!isCustomer && !tech) return res.json([]);
    const since = new Date(Date.now() - WINDOW_DAYS * 24 * 60 * 60 * 1000);
    const events = await prisma.bookingEvent.findMany({
      where: {
        type: { in: isCustomer ? FOR_CUSTOMER : FOR_TECHNICIAN },
        // Only what someone else did (a customer's own cancel isn't news to them)
        actorRole: { not: isCustomer ? 'CUSTOMER' : 'TECHNICIAN' },
        createdAt: { gt: since },
        booking: isCustomer ? { customerId: req.user.id } : { technicianId: tech!.id },
      },
      orderBy: { createdAt: 'desc' },
      take: LIMIT,
      include: {
        booking: {
          select: {
            id: true, repairRequestId: true,
            repairRequest: { select: { category: { select: { name: true } } } },
            customer: { select: { name: true } },
            technician: { select: { user: { select: { name: true } } } },
          },
        },
      },
    });
    const planEvents = await prisma.planVisitEvent.findMany({
      where: {
        type: { in: isCustomer ? PLAN_FOR_CUSTOMER : PLAN_FOR_TECHNICIAN },
        actorRole: { not: isCustomer ? 'CUSTOMER' : 'TECHNICIAN' },
        createdAt: { gt: since },
        visit: { subscription: isCustomer ? { customerId: req.user.id } : { technicianId: tech!.id } },
      },
      orderBy: { createdAt: 'desc' },
      take: LIMIT,
      include: {
        visit: {
          select: {
            id: true, number: true, subscriptionId: true,
            subscription: {
              select: {
                visitsTotal: true, plan: { select: { name: true } }, customer: { select: { name: true } },
                technician: { select: { user: { select: { name: true } } } },
              },
            },
          },
        },
      },
    });
    const bookingItems = events.map(e => ({
      id: e.id,
      type: e.type,
      actorRole: e.actorRole,
      createdAt: e.createdAt,
      bookingId: e.booking.id,
      requestId: e.booking.repairRequestId,
      categoryName: e.booking.repairRequest.category.name,
      // The other person on the booking
      name: isCustomer ? e.booking.technician.user.name : e.booking.customer.name,
    }));
    const planItems = planEvents.map(e => {
      const sub = e.visit.subscription;
      return {
        id: e.id,
        type: `PLAN_${e.type}`,
        actorRole: e.actorRole,
        createdAt: e.createdAt,
        visitId: e.visit.id,
        subscriptionId: e.visit.subscriptionId,
        visitNumber: e.visit.number,
        visitsTotal: sub.visitsTotal,
        categoryName: sub.plan.name,
        name: isCustomer ? sub.technician?.user.name ?? '' : sub.customer.name,
      };
    });
    res.json([...bookingItems, ...planItems]
      .sort((a, b) => b.createdAt.getTime() - a.createdAt.getTime())
      .slice(0, LIMIT));
  } catch (e) { next(e); }
});
