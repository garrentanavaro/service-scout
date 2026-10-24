import { z } from 'zod';

export const subscribeSchema = z.object({
  body: z.object({
    planId: z.string().min(1),
    units: z.array(z.object({
      name: z.string().trim().min(2, 'Name each unit').max(40),
      categoryId: z.string().min(1),
    })).min(1, 'Add at least one unit').max(20),
    address: z.string().trim().min(5, 'Add the address for the visits').max(200),
    latitude: z.number().min(-90).max(90).nullable().optional(),
    longitude: z.number().min(-180).max(180).nullable().optional(),
    firstVisitAt: z.string().datetime(),
  })
});

export const rescheduleSchema = z.object({
  body: z.object({ scheduledAt: z.string().datetime() })
});

export const visitCompleteSchema = z.object({
  body: z.object({ note: z.string().trim().max(300).nullable().optional() })
});

// AD10: a plan's price is per period (a year or a month); visits are per period too
export const planSchema = z.object({
  body: z.object({
    name: z.string().trim().min(2).max(40),
    description: z.string().trim().max(200).nullable().optional(),
    price: z.number().min(1000).max(100_000_000),
    period: z.enum(['YEAR', 'MONTH']),
    visits: z.number().int().min(1).max(52),
    maxUnits: z.number().int().min(1).max(20),
    categoryIds: z.array(z.string().min(1)).min(1, 'Pick at least one service'),
    active: z.boolean().optional(),
  })
});
