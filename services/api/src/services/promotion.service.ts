import { PrismaClient, Promotion } from '@prisma/client';
import { createSnapTransaction, getStatus, isConfigured, isProduction, methodOf, resultOf } from '../utils/midtrans';
const prisma = new PrismaClient();

/**
 * T9, as in Figma. Promoted (Rp 25.000 a week) gives a Promoted label; in matching it only breaks ties
 * after rating, so a better-rated technician still comes first. The Verified badge (Rp 49.000 a year)
 * puts a check next to the name and needs an approved certificate.
 */
export const PROMOTION_PLANS = {
  WEEK: { days: 7, price: 25_000 },
  TWO_WEEKS: { days: 14, price: 50_000 },
  MONTH: { days: 30, price: 100_000 },
  BADGE: { days: 365, price: 49_000 },
} as const;
export type PromotionPlan = keyof typeof PROMOTION_PLANS;
const BADGE = 'BADGE';
/** A boost and a badge run side by side, so each only follows its own kind. */
const sameKind = (plan: string) => (plan === BADGE ? { plan: BADGE } : { plan: { not: BADGE } });

// A Snap page stays valid for 24 hours; reuse it a little less than that
const REUSE_PAGE_MS = 20 * 60 * 60 * 1000;
const DAY_MS = 24 * 60 * 60 * 1000;

export class PromotionService {
  /** Technicians (of [ids]) with a boost running right now. */
  static promotedIds(ids: string[]) { return this.runningIds(ids, 'WEEK'); }

  /** Technicians (of [ids]) whose Verified badge is running. */
  static verifiedIds(ids: string[]) { return this.runningIds(ids, BADGE); }

  private static async runningIds(ids: string[], plan: string): Promise<Set<string>> {
    if (ids.length === 0) return new Set();
    const now = new Date();
    const rows = await prisma.promotion.findMany({
      where: { technicianId: { in: ids }, status: 'PAID', startsAt: { lte: now }, endsAt: { gt: now }, ...sameKind(plan) },
      select: { technicianId: true },
    });
    return new Set(rows.map(r => r.technicianId));
  }

  private static async technicianOf(userId: string) {
    const tech = await prisma.technician.findUnique({ where: { userId }, include: { user: true } });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician profile not found' };
    return tech;
  }

  /** T9: the plans, the boost and badge running now (if any), and a payment page still waiting (if any). */
  static async overview(userId: string) {
    const tech = await this.technicianOf(userId);
    const now = new Date();
    const [active, badge, pending] = await Promise.all([
      prisma.promotion.findFirst({
        where: { technicianId: tech.id, status: 'PAID', endsAt: { gt: now }, ...sameKind('WEEK') },
        orderBy: { endsAt: 'desc' },
      }),
      prisma.promotion.findFirst({
        where: { technicianId: tech.id, status: 'PAID', endsAt: { gt: now }, ...sameKind(BADGE) },
        orderBy: { endsAt: 'desc' },
      }),
      prisma.promotion.findFirst({
        where: { technicianId: tech.id, status: 'PENDING', updatedAt: { gt: new Date(Date.now() - REUSE_PAGE_MS) } },
        orderBy: { createdAt: 'desc' },
      }),
    ]);
    return {
      plans: Object.entries(PROMOTION_PLANS).filter(([plan]) => plan !== BADGE).map(([plan, p]) => ({ plan, days: p.days, price: p.price })),
      active: active && { id: active.id, plan: active.plan, startsAt: active.startsAt, endsAt: active.endsAt, method: active.method },
      badge: {
        price: PROMOTION_PLANS.BADGE.price,
        endsAt: badge?.endsAt ?? null,
        // Figma: "Needs approved ID and certificate"
        canBuy: tech.verificationStatus === 'APPROVED' && tech.isCertified,
      },
      pending: pending && { id: pending.id, plan: pending.plan, price: pending.price, redirectUrl: pending.redirectUrl },
      canBuy: tech.verificationStatus === 'APPROVED',
      sandbox: !isProduction(),
    };
  }

  /** Starts (or reopens) the Midtrans page for a boost. Only verified technicians can boost. */
  static async start(userId: string, plan: PromotionPlan) {
    const tech = await this.technicianOf(userId);
    if (tech.verificationStatus !== 'APPROVED') throw { code: 'BAD_REQUEST', message: 'Get verified before boosting your profile' };
    if (plan === BADGE && !tech.isCertified) throw { code: 'BAD_REQUEST', message: 'The Verified badge needs an accepted certificate' };
    if (!isConfigured()) throw { code: 'PAYMENT_UNAVAILABLE', message: 'Payments are not set up on the server yet' };
    const { days, price } = PROMOTION_PLANS[plan];

    const open = await prisma.promotion.findFirst({
      where: { technicianId: tech.id, plan, status: 'PENDING', updatedAt: { gt: new Date(Date.now() - REUSE_PAGE_MS) } },
      orderBy: { createdAt: 'desc' },
    });
    if (open?.redirectUrl) return this.session(open);

    const orderId = `PR-${tech.id.slice(0, 8)}-${Date.now()}`;
    const snap = await createSnapTransaction({
      orderId,
      amount: price,
      itemName: plan === BADGE ? 'ServiceScout Verified badge · 1 year' : `ServiceScout Promoted · ${days} days`,
      customer: { name: tech.user.name, email: tech.user.email, phone: tech.user.phone },
    });
    const promotion = await prisma.promotion.create({
      data: { technicianId: tech.id, plan, days, price, orderId, redirectUrl: snap.redirect_url },
    });
    return this.session(promotion);
  }

  private static session(p: Promotion) {
    return { promotionId: p.id, orderId: p.orderId, redirectUrl: p.redirectUrl, sandbox: !isProduction() };
  }

  /** Asks Midtrans about a boost payment and saves the answer, then returns the overview. */
  static async refresh(userId: string, promotionId: string) {
    const tech = await this.technicianOf(userId);
    const promotion = await prisma.promotion.findUnique({ where: { id: promotionId } });
    if (!promotion || promotion.technicianId !== tech.id) throw { code: 'NOT_FOUND', message: 'Promotion not found' };
    if (promotion.status === 'PENDING' && isConfigured()) await this.apply(promotion, await getStatus(promotion.orderId));
    return this.overview(userId);
  }

  /** Called from the Midtrans notification for PR- orders (the signature was checked already). */
  static async handleOrder(orderId: string) {
    const promotion = await prisma.promotion.findUnique({ where: { orderId } });
    if (promotion) await this.apply(promotion, await getStatus(orderId));
  }

  /**
   * PAID starts the boost now, or right after another one that is still running. The app's resume check
   * and its poll can arrive together, so only a row that is still PENDING gets updated.
   */
  private static async apply(promotion: Promotion, status: any) {
    if (promotion.status === 'PAID' || status?.order_id !== promotion.orderId) return;
    const result = resultOf(status);
    if (result === 'PAID') {
      const running = await prisma.promotion.findFirst({
        where: { technicianId: promotion.technicianId, id: { not: promotion.id }, status: 'PAID', endsAt: { gt: new Date() }, ...sameKind(promotion.plan) },
        orderBy: { endsAt: 'desc' },
      });
      const startsAt = running?.endsAt ?? new Date();
      await prisma.promotion.updateMany({
        where: { id: promotion.id, status: 'PENDING' },
        data: {
          status: 'PAID',
          method: methodOf(status.payment_type),
          startsAt,
          endsAt: new Date(startsAt.getTime() + promotion.days * DAY_MS),
        },
      });
    } else if (result === 'FAILED') {
      await prisma.promotion.updateMany({ where: { id: promotion.id, status: 'PENDING' }, data: { status: 'FAILED' } });
    }
  }
}
