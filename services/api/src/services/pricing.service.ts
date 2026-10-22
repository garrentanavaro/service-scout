import { PrismaClient, PricingSettings } from '@prisma/client';
const prisma = new PrismaClient();

/** What a technician's price is built from (shown on C5, T7 and admin screens). */
export interface PriceAdjustment { key: 'CERTIFIED' | 'TOP_RATED' | 'NEW'; percent: number }
export interface TechnicianPrice {
  standardPrice: number;
  adjustments: PriceAdjustment[];
  totalPercent: number; // after the cap
  finalPrice: number;
}

/** The facts the rules look at. */
export interface PricedTechnician { isCertified: boolean; rating: number; totalReviews: number; completedJobs: number }

/** Prices are rounded to the nearest Rp 1.000 so they read cleanly (130.000 + 15% → 150.000). */
const roundPrice = (value: number) => Math.round(value / 1000) * 1000;

export class PricingService {
  static async settings(): Promise<PricingSettings> {
    return prisma.pricingSettings.upsert({ where: { id: 1 }, create: { id: 1 }, update: {} });
  }

  static async updateSettings(data: Partial<Omit<PricingSettings, 'id' | 'updatedAt'>>) {
    await this.settings();
    return prisma.pricingSettings.update({ where: { id: 1 }, data });
  }

  /** Which adjustments apply, and their total after the cap (the cap only limits increases). */
  static adjustmentsFor(t: PricedTechnician, s: PricingSettings): { adjustments: PriceAdjustment[]; totalPercent: number } {
    const adjustments: PriceAdjustment[] = [];
    if (t.isCertified && s.certifiedPct !== 0) adjustments.push({ key: 'CERTIFIED', percent: s.certifiedPct });
    if (t.rating >= s.topRatedMinRating && t.totalReviews >= s.topRatedMinReviews && s.topRatedPct !== 0) {
      adjustments.push({ key: 'TOP_RATED', percent: s.topRatedPct });
    }
    if (t.completedJobs < s.newTechMaxJobs && s.newTechPct !== 0) adjustments.push({ key: 'NEW', percent: s.newTechPct });
    const sum = adjustments.reduce((acc, a) => acc + a.percent, 0);
    return { adjustments, totalPercent: Math.min(sum, s.maxTotalPct) };
  }

  static priceFor(standardPrice: number, t: PricedTechnician, s: PricingSettings): TechnicianPrice {
    const { adjustments, totalPercent } = this.adjustmentsFor(t, s);
    return { standardPrice, adjustments, totalPercent, finalPrice: roundPrice(standardPrice * (1 + totalPercent / 100)) };
  }

  /** Finished jobs per technician (for the "new technician" rule), in one query. */
  static async completedJobs(technicianIds: string[]): Promise<Map<string, number>> {
    if (technicianIds.length === 0) return new Map();
    const rows = await prisma.booking.groupBy({
      by: ['technicianId'],
      where: { technicianId: { in: technicianIds }, status: 'COMPLETED' },
      _count: { _all: true },
    });
    return new Map(rows.map(r => [r.technicianId, r._count._all]));
  }

  /** One technician's price for one category (booking, public profile). */
  static async priceForTechnician(technicianId: string, categoryId: string): Promise<TechnicianPrice> {
    const [tech, category, s, jobs] = await Promise.all([
      prisma.technician.findUnique({ where: { id: technicianId } }),
      prisma.serviceCategory.findUnique({ where: { id: categoryId } }),
      this.settings(),
      this.completedJobs([technicianId]),
    ]);
    if (!tech || !category) throw { code: 'NOT_FOUND', message: 'Technician or category not found' };
    return this.priceFor(category.basePrice, { ...tech, completedJobs: jobs.get(technicianId) ?? 0 }, s);
  }
}
