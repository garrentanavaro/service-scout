import { PrismaClient, CustomerSubscription, Prisma } from '@prisma/client';
import { createSnapTransaction, getStatus, isConfigured, isProduction, methodOf, resultOf } from '../utils/midtrans';
import { haversineDistance } from '../utils/haversine';
import { isSuspended } from '../utils/suspension';
import { COMMISSION_RATE } from './booking.service';
const prisma = new PrismaClient();

/** Plan visits only go to technicians rated this high or better. */
export const PLAN_MIN_RATING = 4.7;
// A Snap page stays valid for 24 hours; reuse it a little less than that
const REUSE_PAGE_MS = 20 * 60 * 60 * 1000;
const DAY_MS = 24 * 60 * 60 * 1000;
// A visit can be moved to at least this far ahead, so the technician has time to plan
export const RESCHEDULE_NOTICE_MS = DAY_MS;

export interface PlanUnit { name: string; categoryId: string }

// A plan can be renewed from this long before it ends until this long after
export const RENEW_WINDOW_MS = 30 * DAY_MS;

const subscriptionInclude = {
  plan: true,
  technician: { include: { user: { select: { name: true, phone: true, avatarUrl: true } } } },
  visits: { orderBy: { number: 'asc' as const } },
  renewals: { orderBy: { createdAt: 'desc' as const } },
} satisfies Prisma.CustomerSubscriptionInclude;

type FullSubscription = Prisma.CustomerSubscriptionGetPayload<{ include: typeof subscriptionInclude }>;

/** Ends within the window, or ended less than the window ago, and the plan is still sold. */
function canRenew(sub: { status: string; endsAt: Date | null; plan: { active: boolean } }, now = Date.now()) {
  if (!sub.endsAt || !sub.plan.active || !['ACTIVE', 'EXPIRED'].includes(sub.status)) return false;
  const left = sub.endsAt.getTime() - now;
  return left <= RENEW_WINDOW_MS && left >= -RENEW_WINDOW_MS;
}

/** What a technician earns per plan visit: the plan's price per visit minus the 12% commission, to the nearest Rp 1.000. */
const payoutFor = (price: number, visits: number) => Math.round(price / visits * (1 - COMMISSION_RATE) / 1000) * 1000;

/** When the plan ends: a year or a month after it starts. */
function endOf(start: Date, period: 'YEAR' | 'MONTH') {
  const end = new Date(start);
  if (period === 'YEAR') end.setFullYear(end.getFullYear() + 1); else end.setMonth(end.getMonth() + 1);
  return end;
}

export class SubscriptionService {
  // PLANS ----------------------------------------------------------------

  /** C15: plans open for sign-up, with the names of the services they cover. */
  static async plans() {
    const [plans, categories, counts] = await Promise.all([
      prisma.subscriptionPlan.findMany({ where: { active: true }, orderBy: [{ period: 'asc' }, { price: 'asc' }] }), // yearly plans first
      prisma.serviceCategory.findMany(),
      prisma.customerSubscription.groupBy({ by: ['planId'], where: { status: 'ACTIVE' }, _count: { _all: true } }),
    ]);
    // C15 "Most popular": the plan with the most active subscribers, when one clearly leads
    const ranked = counts.map(c => ({ planId: c.planId, n: c._count._all })).sort((a, b) => b.n - a.n);
    const popularId = ranked.length > 0 && ranked[0].n > 0 && ranked[0].n !== ranked[1]?.n ? ranked[0].planId : null;
    return plans.map(p => ({ ...p, categories: categories.filter(c => p.categoryIds.includes(c.id)), popular: p.id === popularId }));
  }

  /** AD10: every plan with its active subscriber count, plus totals. */
  static async adminPlans() {
    await this.expireOld();
    const [plans, categories, counts, revenue, renewalRevenue, renewed, lapsed] = await Promise.all([
      prisma.subscriptionPlan.findMany({ orderBy: { createdAt: 'asc' } }),
      prisma.serviceCategory.findMany(),
      prisma.customerSubscription.groupBy({ by: ['planId'], where: { status: 'ACTIVE' }, _count: { _all: true } }),
      prisma.customerSubscription.aggregate({ where: { status: { in: ['ACTIVE', 'EXPIRED'] } }, _sum: { price: true } }),
      prisma.subscriptionRenewal.aggregate({ where: { status: 'PAID' }, _sum: { price: true } }),
      prisma.customerSubscription.count({ where: { renewals: { some: { status: 'PAID' } } } }),
      // Ended past the renewal window without a renewal
      prisma.customerSubscription.count({ where: { status: 'EXPIRED', endsAt: { lt: new Date(Date.now() - RENEW_WINDOW_MS) }, renewals: { none: { status: 'PAID' } } } }),
    ]);
    const subscribers = new Map(counts.map(c => [c.planId, c._count._all]));
    return {
      plans: plans.map(p => ({ ...p, categories: categories.filter(c => p.categoryIds.includes(c.id)), subscribers: subscribers.get(p.id) ?? 0 })),
      activeSubscribers: counts.reduce((sum, c) => sum + c._count._all, 0),
      revenue: (revenue._sum.price ?? 0) + (renewalRevenue._sum.price ?? 0),
      // AD10 "Renewal": plans renewed out of those that came up for renewal; null until one has
      renewalRate: renewed + lapsed > 0 ? renewed / (renewed + lapsed) : null,
    };
  }

  static async savePlan(id: string | null, data: {
    name: string; description?: string | null; price: number; period: 'YEAR' | 'MONTH';
    visits: number; maxUnits: number; categoryIds: string[]; active?: boolean;
  }) {
    const known = await prisma.serviceCategory.count({ where: { id: { in: data.categoryIds } } });
    if (known !== data.categoryIds.length) throw { code: 'BAD_REQUEST', message: 'Unknown service in the plan' };
    const clash = await prisma.subscriptionPlan.findFirst({
      where: { name: { equals: data.name, mode: 'insensitive' }, ...(id ? { id: { not: id } } : {}) },
    });
    if (clash) throw { code: 'CONFLICT', message: 'A plan with this name already exists' };
    // Existing subscribers keep what they paid; changes apply to new sign-ups
    if (id) {
      const plan = await prisma.subscriptionPlan.findUnique({ where: { id } });
      if (!plan) throw { code: 'NOT_FOUND', message: 'Plan not found' };
      return prisma.subscriptionPlan.update({ where: { id }, data });
    }
    return prisma.subscriptionPlan.create({ data });
  }

  // CUSTOMER -------------------------------------------------------------

  /** Plans past their end date become EXPIRED (checked on read, so no scheduled job is needed). */
  private static async expireOld() {
    await prisma.customerSubscription.updateMany({ where: { status: 'ACTIVE', endsAt: { lt: new Date() } }, data: { status: 'EXPIRED' } });
  }

  /** C15 My plan: the active plan, one still waiting for payment, one that just ended (to renew), or null. */
  static async mine(customerId: string) {
    await this.expireOld();
    const sub = await prisma.customerSubscription.findFirst({
      where: {
        customerId,
        OR: [
          { status: 'ACTIVE' },
          { status: 'PENDING_PAYMENT', updatedAt: { gt: new Date(Date.now() - REUSE_PAGE_MS) } },
          { status: 'EXPIRED', endsAt: { gt: new Date(Date.now() - RENEW_WINDOW_MS) } },
        ],
      },
      orderBy: { createdAt: 'desc' },
      include: subscriptionInclude,
    });
    return sub ? this.forCustomer(sub) : null;
  }

  private static forCustomer(sub: FullSubscription) {
    const { technician, renewals, ...rest } = sub;
    const pending = renewals.find(r => r.status === 'PENDING' && r.updatedAt.getTime() > Date.now() - REUSE_PAGE_MS);
    return {
      ...rest,
      sandbox: !isProduction(),
      technician: technician && { id: technician.id, name: technician.user.name, avatarUrl: technician.user.avatarUrl, rating: technician.rating, totalReviews: technician.totalReviews },
      renewal: {
        canRenew: canRenew(sub),
        price: sub.plan.price,
        visits: sub.plan.visits,
        pending: pending ? { id: pending.id, redirectUrl: pending.redirectUrl } : null,
        renewedTimes: renewals.filter(r => r.status === 'PAID').length,
      },
    };
  }

  /** C15 "Renew": opens (or reopens) the Midtrans page for another period at today's plan price. */
  static async renew(customerId: string, subscriptionId: string) {
    await this.expireOld();
    const sub = await prisma.customerSubscription.findUnique({ where: { id: subscriptionId }, include: { plan: true, customer: true } });
    if (!sub || sub.customerId !== customerId) throw { code: 'NOT_FOUND', message: 'Plan not found' };
    if (!canRenew(sub)) throw { code: 'BAD_REQUEST', message: 'This plan can be renewed in its last 30 days or within 30 days after it ends' };
    const other = await prisma.customerSubscription.findFirst({ where: { customerId, status: 'ACTIVE', id: { not: sub.id } } });
    if (other) throw { code: 'CONFLICT', message: 'You already have another active plan' };
    if (!isConfigured()) throw { code: 'PAYMENT_UNAVAILABLE', message: 'Payments are not set up on the server yet' };

    const open = await prisma.subscriptionRenewal.findFirst({
      where: { subscriptionId, status: 'PENDING', updatedAt: { gt: new Date(Date.now() - REUSE_PAGE_MS) } },
      orderBy: { createdAt: 'desc' },
    });
    if (open?.redirectUrl) return { renewalId: open.id, orderId: open.orderId, redirectUrl: open.redirectUrl, sandbox: !isProduction() };

    const orderId = `PL-R-${sub.id.slice(0, 8)}-${Date.now()}`;
    const snap = await createSnapTransaction({
      orderId,
      amount: sub.plan.price,
      itemName: `ServiceScout ${sub.plan.name} plan renewal`,
      customer: { name: sub.customer.name, email: sub.customer.email, phone: sub.customer.phone },
    });
    const renewal = await prisma.subscriptionRenewal.create({
      data: { subscriptionId, price: sub.plan.price, visits: sub.plan.visits, orderId, redirectUrl: snap.redirect_url },
    });
    return { renewalId: renewal.id, orderId, redirectUrl: snap.redirect_url, sandbox: !isProduction() };
  }

  /**
   * PAID adds another period after the current end (or from today if it already ended) and lays out
   * its visits the same way as the first period. Only a renewal still PENDING is applied, once.
   */
  private static async applyRenewal(renewalId: string, status: any) {
    const renewal = await prisma.subscriptionRenewal.findUnique({ where: { id: renewalId }, include: { subscription: { include: { plan: true } } } });
    if (!renewal || renewal.status !== 'PENDING' || status?.order_id !== renewal.orderId) return;
    const result = resultOf(status);
    if (result === 'FAILED') {
      await prisma.subscriptionRenewal.updateMany({ where: { id: renewal.id, status: 'PENDING' }, data: { status: 'FAILED' } });
      return;
    }
    if (result !== 'PAID') return;
    const sub = renewal.subscription;
    const now = new Date();
    const base = sub.endsAt && sub.endsAt > now ? sub.endsAt : now;
    const endsAt = endOf(base, sub.plan.period);
    const gap = (endsAt.getTime() - base.getTime()) / renewal.visits;
    const payout = payoutFor(renewal.price, renewal.visits);
    const technicianId = sub.technicianId ?? await this.bestTechnician(sub.plan.categoryIds, sub.latitude, sub.longitude);
    await prisma.$transaction(async tx => {
      const { count } = await tx.subscriptionRenewal.updateMany({
        where: { id: renewal.id, status: 'PENDING' },
        data: { status: 'PAID', method: methodOf(status.payment_type), paidAt: now },
      });
      if (count === 0) return;
      await tx.customerSubscription.update({
        where: { id: sub.id },
        data: { status: 'ACTIVE', endsAt, visitsTotal: { increment: renewal.visits }, technicianId },
      });
      await tx.planVisit.createMany({
        data: Array.from({ length: renewal.visits }, (_, i) => ({
          subscriptionId: sub.id, number: sub.visitsTotal + i + 1, payout,
          scheduledAt: new Date(base.getTime() + Math.round(i * gap / DAY_MS) * DAY_MS),
        })),
      });
    });
  }

  /** Starts the Midtrans payment for a plan. The plan only becomes ACTIVE once Midtrans reports it paid. */
  static async subscribe(customerId: string, input: {
    planId: string; units: PlanUnit[]; address: string; latitude?: number | null; longitude?: number | null; firstVisitAt: string;
  }) {
    await this.expireOld();
    const active = await prisma.customerSubscription.findFirst({ where: { customerId, status: 'ACTIVE' } });
    if (active) throw { code: 'CONFLICT', message: 'You already have an active plan' };
    const plan = await prisma.subscriptionPlan.findUnique({ where: { id: input.planId } });
    if (!plan || !plan.active) throw { code: 'NOT_FOUND', message: 'Plan not found' };
    if (input.units.length > plan.maxUnits) throw { code: 'BAD_REQUEST', message: `This plan covers up to ${plan.maxUnits} units` };
    if (input.units.some(u => !plan.categoryIds.includes(u.categoryId))) throw { code: 'BAD_REQUEST', message: 'A unit is not covered by this plan' };
    const firstVisitAt = new Date(input.firstVisitAt);
    if (firstVisitAt.getTime() < Date.now()) throw { code: 'BAD_REQUEST', message: 'Pick a first visit in the future' };
    if (!isConfigured()) throw { code: 'PAYMENT_UNAVAILABLE', message: 'Payments are not set up on the server yet' };

    const customer = await prisma.user.findUniqueOrThrow({ where: { id: customerId } });
    const orderId = `PL-${customerId.slice(0, 8)}-${Date.now()}`;
    const snap = await createSnapTransaction({
      orderId,
      amount: plan.price,
      itemName: `ServiceScout ${plan.name} plan`,
      customer: { name: customer.name, email: customer.email, phone: customer.phone },
    });
    // A page left unpaid is replaced, so only one plan waits for payment at a time
    await prisma.customerSubscription.updateMany({ where: { customerId, status: 'PENDING_PAYMENT' }, data: { status: 'CANCELLED' } });
    const sub = await prisma.customerSubscription.create({
      data: {
        customerId, planId: plan.id, price: plan.price, visitsTotal: plan.visits,
        units: input.units as unknown as Prisma.InputJsonValue,
        address: input.address, latitude: input.latitude ?? null, longitude: input.longitude ?? null,
        firstVisitAt, orderId, redirectUrl: snap.redirect_url,
      },
    });
    return { subscriptionId: sub.id, orderId, redirectUrl: snap.redirect_url, sandbox: !isProduction() };
  }

  /** Asks Midtrans about the plan payment (no webhook locally), then returns the plan. */
  static async refresh(customerId: string, subscriptionId: string) {
    const sub = await prisma.customerSubscription.findUnique({ where: { id: subscriptionId } });
    if (!sub || sub.customerId !== customerId) throw { code: 'NOT_FOUND', message: 'Plan not found' };
    if (sub.status === 'PENDING_PAYMENT' && isConfigured()) await this.apply(sub, await getStatus(sub.orderId));
    const renewal = await prisma.subscriptionRenewal.findFirst({ where: { subscriptionId, status: 'PENDING' }, orderBy: { createdAt: 'desc' } });
    if (renewal && isConfigured()) await this.applyRenewal(renewal.id, await getStatus(renewal.orderId));
    const fresh = await prisma.customerSubscription.findUniqueOrThrow({ where: { id: subscriptionId }, include: subscriptionInclude });
    return this.forCustomer(fresh);
  }

  /** Called from the Midtrans notification for PL- orders (the signature was checked already). */
  static async handleOrder(orderId: string) {
    const sub = await prisma.customerSubscription.findUnique({ where: { orderId } });
    if (sub) return this.apply(sub, await getStatus(orderId));
    const renewal = await prisma.subscriptionRenewal.findUnique({ where: { orderId } });
    if (renewal) await this.applyRenewal(renewal.id, await getStatus(orderId));
  }

  /**
   * PAID activates the plan, lays out its visits from the first visit on, and assigns the best
   * top-rated technician. Only a row still waiting for payment is updated, so a refresh and a
   * webhook arriving together activate it once.
   */
  private static async apply(sub: CustomerSubscription, status: any) {
    if (sub.status !== 'PENDING_PAYMENT' || status?.order_id !== sub.orderId) return;
    const result = resultOf(status);
    if (result === 'FAILED') {
      await prisma.customerSubscription.updateMany({ where: { id: sub.id, status: 'PENDING_PAYMENT' }, data: { status: 'CANCELLED' } });
      return;
    }
    if (result !== 'PAID') return;
    const plan = await prisma.subscriptionPlan.findUniqueOrThrow({ where: { id: sub.planId } });
    const now = new Date();
    const endsAt = endOf(now, plan.period);
    const technicianId = await this.bestTechnician(plan.categoryIds, sub.latitude, sub.longitude);
    // Visits spread evenly over the plan: 4 a year = every 3 months
    const gap = (endOf(sub.firstVisitAt, plan.period).getTime() - sub.firstVisitAt.getTime()) / sub.visitsTotal;
    const payout = payoutFor(sub.price, sub.visitsTotal);
    await prisma.$transaction(async tx => {
      const { count } = await tx.customerSubscription.updateMany({
        where: { id: sub.id, status: 'PENDING_PAYMENT' },
        data: { status: 'ACTIVE', method: methodOf(status.payment_type), paidAt: now, startsAt: now, endsAt, technicianId },
      });
      if (count === 0) return;
      await tx.planVisit.createMany({
        data: Array.from({ length: sub.visitsTotal }, (_, i) => ({
          subscriptionId: sub.id, number: i + 1, payout, scheduledAt: new Date(sub.firstVisitAt.getTime() + Math.round(i * gap / DAY_MS) * DAY_MS),
        })),
      });
    });
  }

  /** Approved, not suspended, rated PLAN_MIN_RATING+, offers one of the plan's services; closest first, then best rated. */
  private static async bestTechnician(categoryIds: string[], lat: number | null, lng: number | null) {
    const candidates = await prisma.technician.findMany({
      where: { verificationStatus: 'APPROVED', rating: { gte: PLAN_MIN_RATING }, services: { some: { categoryId: { in: categoryIds } } } },
      include: { user: true },
    });
    const ranked = candidates
      .filter(t => !isSuspended(t.user))
      .map(t => ({ t, km: lat != null && lng != null && t.latitude != null && t.longitude != null ? haversineDistance(lat, lng, t.latitude, t.longitude) : Infinity }))
      .sort((a, b) => a.km - b.km || b.t.rating - a.t.rating);
    return ranked[0]?.t.id ?? null;
  }

  // TECHNICIAN (T10) -----------------------------------------------------

  private static async technicianOf(userId: string) {
    const tech = await prisma.technician.findUnique({ where: { userId }, include: { services: true } });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician profile not found' };
    return tech;
  }

  /**
   * The customer moves an upcoming visit (My plan "Reschedule"). The new time must be at least a day
   * ahead, inside the plan, and between the visits before and after it. With no technician yet it
   * moves straight away; otherwise it waits for the technician's answer (a new request replaces the old).
   */
  static async reschedule(customerId: string, visitId: string, when: string) {
    const visit = await prisma.planVisit.findUnique({ where: { id: visitId }, include: { subscription: { include: { visits: true } } } });
    if (!visit || visit.subscription.customerId !== customerId) throw { code: 'NOT_FOUND', message: 'Visit not found' };
    const sub = visit.subscription;
    if (sub.status !== 'ACTIVE') throw { code: 'BAD_REQUEST', message: 'This plan is no longer active' };
    if (visit.status !== 'SCHEDULED') throw { code: 'BAD_REQUEST', message: 'This visit already started' };
    const at = new Date(when);
    if (at.getTime() < Date.now() + RESCHEDULE_NOTICE_MS) throw { code: 'BAD_REQUEST', message: 'Pick a time at least a day from now' };
    if (sub.endsAt && at > sub.endsAt) throw { code: 'BAD_REQUEST', message: 'Pick a time before your plan ends' };
    const before = sub.visits.find(v => v.number === visit.number - 1);
    const after = sub.visits.find(v => v.number === visit.number + 1);
    if ((before && at <= before.scheduledAt) || (after && at >= after.scheduledAt)) {
      throw { code: 'BAD_REQUEST', message: 'Pick a time between the visits before and after this one' };
    }
    if (!sub.technicianId) {
      await prisma.planVisit.update({ where: { id: visitId }, data: { scheduledAt: at, proposedAt: null, events: { create: { type: 'RESCHEDULED', actorRole: 'CUSTOMER' } } } });
    } else {
      await prisma.planVisit.update({ where: { id: visitId }, data: { proposedAt: at, events: { create: { type: 'RESCHEDULE_REQUESTED', actorRole: 'CUSTOMER' } } } });
    }
    return this.mine(customerId);
  }

  /** The technician accepts or declines the customer's new time for a visit. */
  static async answerReschedule(userId: string, visitId: string, accept: boolean) {
    const visit = await this.ownVisit(userId, visitId);
    if (!visit.proposedAt) throw { code: 'BAD_REQUEST', message: 'No new time to answer' };
    await prisma.planVisit.update({
      where: { id: visitId },
      data: {
        ...(accept && { scheduledAt: visit.proposedAt }),
        proposedAt: null,
        events: { create: { type: accept ? 'RESCHEDULE_ACCEPTED' : 'RESCHEDULE_DECLINED', actorRole: 'TECHNICIAN' } },
      },
    });
    return this.visitDetail(userId, visitId);
  }

  /** T10 Plans tab: own upcoming visits, and plans still looking for a technician (only if rated high enough). */
  static async technicianOverview(userId: string) {
    await this.expireOld();
    const tech = await this.technicianOf(userId);
    const eligible = tech.verificationStatus === 'APPROVED' && tech.rating >= PLAN_MIN_RATING;
    const [visits, open] = await Promise.all([
      prisma.planVisit.findMany({
        where: { status: { not: 'COMPLETED' }, subscription: { technicianId: tech.id, status: 'ACTIVE' } },
        orderBy: [{ scheduledAt: 'asc' }, { number: 'asc' }],
        include: { subscription: { include: { plan: true, customer: { select: { name: true } } } } },
      }),
      eligible
        ? prisma.customerSubscription.findMany({
            where: { status: 'ACTIVE', technicianId: null, plan: { categoryIds: { hasSome: tech.services.map(s => s.categoryId) } } },
            orderBy: { firstVisitAt: 'asc' },
            include: { plan: true, customer: { select: { name: true } }, visits: { where: { status: 'SCHEDULED' }, orderBy: { number: 'asc' }, take: 1 } },
          })
        : Promise.resolve([]),
    ]);
    // One card per plan: its next visit (the rest follow once that one is done)
    const next = visits.filter((v, i) => visits.findIndex(w => w.subscriptionId === v.subscriptionId) === i);
    return {
      eligible,
      minRating: PLAN_MIN_RATING,
      visits: next.map(v => this.visitRow(v)),
      open: open.map(s => ({
        subscriptionId: s.id,
        customerName: s.customer.name,
        planName: s.plan.name,
        address: s.address,
        units: (s.units as unknown as PlanUnit[]).length,
        visitsTotal: s.visitsTotal,
        nextVisitAt: s.visits[0]?.scheduledAt ?? null,
        payout: payoutFor(s.price, s.visitsTotal),
      })),
    };
  }

  private static visitRow(v: any) {
    return {
      id: v.id,
      number: v.number,
      visitsTotal: v.subscription.visitsTotal,
      scheduledAt: v.scheduledAt,
      proposedAt: v.proposedAt,
      completedAt: v.completedAt,
      status: v.status,
      payout: v.payout,
      planName: v.subscription.plan.name,
      customerName: v.subscription.customer.name,
      units: (v.subscription.units as PlanUnit[]).length,
    };
  }

  /** T10 Plan visit detail: customer, address, units checklist, and the note from the visit before. */
  static async visitDetail(userId: string, visitId: string) {
    const tech = await this.technicianOf(userId);
    const visit = await prisma.planVisit.findUnique({
      where: { id: visitId },
      include: {
        subscription: {
          include: {
            plan: true,
            customer: { select: { id: true, name: true, phone: true, avatarUrl: true } },
            visits: { where: { status: 'COMPLETED' }, orderBy: { number: 'desc' }, take: 1 },
          },
        },
      },
    });
    if (!visit || visit.subscription.technicianId !== tech.id) throw { code: 'NOT_FOUND', message: 'Visit not found' };
    const s = visit.subscription;
    const categories = await prisma.serviceCategory.findMany({ where: { id: { in: s.plan.categoryIds } } });
    const last = s.visits[0];
    const distanceKm = s.latitude != null && s.longitude != null && tech.latitude != null && tech.longitude != null
      ? haversineDistance(tech.latitude, tech.longitude, s.latitude, s.longitude) : null;
    return {
      ...this.visitRow(visit),
      subscriptionId: s.id,
      note: visit.note,
      customer: s.customer,
      address: s.address,
      latitude: s.latitude,
      longitude: s.longitude,
      distanceKm,
      unitList: (s.units as unknown as PlanUnit[]).map(u => ({ ...u, categoryName: categories.find(c => c.id === u.categoryId)?.name ?? '' })),
      lastVisit: last && last.id !== visit.id ? { number: last.number, completedAt: last.completedAt, note: last.note } : null,
    };
  }

  /** Take a plan nobody serves yet (rated PLAN_MIN_RATING+ only). The first technician to take it gets it. */
  static async take(userId: string, subscriptionId: string) {
    const tech = await this.technicianOf(userId);
    if (tech.verificationStatus !== 'APPROVED' || tech.rating < PLAN_MIN_RATING) {
      throw { code: 'FORBIDDEN', message: `Plan visits are for technicians rated ${PLAN_MIN_RATING}★ or higher` };
    }
    const { count } = await prisma.customerSubscription.updateMany({
      where: { id: subscriptionId, status: 'ACTIVE', technicianId: null },
      data: { technicianId: tech.id },
    });
    if (count === 0) throw { code: 'CONFLICT', message: 'Another technician already took this plan' };
    return this.technicianOverview(userId);
  }

  /** Start a visit (from its day on) and finish it with an optional note for the next visit. */
  static async startVisit(userId: string, visitId: string) {
    const visit = await this.ownVisit(userId, visitId);
    if (visit.status !== 'SCHEDULED') throw { code: 'BAD_REQUEST', message: 'This visit already started' };
    const earlier = await prisma.planVisit.count({ where: { subscriptionId: visit.subscriptionId, number: { lt: visit.number }, status: { not: 'COMPLETED' } } });
    if (earlier > 0) throw { code: 'BAD_REQUEST', message: 'Finish the earlier visit first' };
    // Starting settles any new time still waiting for an answer
    await prisma.planVisit.update({ where: { id: visitId }, data: { status: 'IN_PROGRESS', startedAt: new Date(), proposedAt: null, events: { create: { type: 'STARTED', actorRole: 'TECHNICIAN' } } } });
    return this.visitDetail(userId, visitId);
  }

  static async completeVisit(userId: string, visitId: string, note?: string | null) {
    const visit = await this.ownVisit(userId, visitId);
    if (visit.status !== 'IN_PROGRESS') throw { code: 'BAD_REQUEST', message: 'Start the visit first' };
    await prisma.planVisit.update({ where: { id: visitId }, data: { status: 'COMPLETED', completedAt: new Date(), note: note?.trim() || null, events: { create: { type: 'COMPLETED', actorRole: 'TECHNICIAN' } } } });
    return this.visitDetail(userId, visitId);
  }

  private static async ownVisit(userId: string, visitId: string) {
    const tech = await this.technicianOf(userId);
    const visit = await prisma.planVisit.findUnique({ where: { id: visitId }, include: { subscription: true } });
    if (!visit || visit.subscription.technicianId !== tech.id) throw { code: 'NOT_FOUND', message: 'Visit not found' };
    if (visit.subscription.status !== 'ACTIVE') throw { code: 'BAD_REQUEST', message: 'This plan is no longer active' };
    return visit;
  }

  /** Finished plan visits for the Earnings screen (their payout is already after the commission). */
  static async completedVisits(technicianId: string) {
    return prisma.planVisit.findMany({
      where: { status: 'COMPLETED', subscription: { technicianId } },
      orderBy: { completedAt: 'desc' },
      include: { subscription: { include: { plan: true, customer: { select: { name: true } } } } },
    });
  }
}
