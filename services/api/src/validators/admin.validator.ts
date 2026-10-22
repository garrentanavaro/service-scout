import { z } from 'zod';
import { VerificationStatus } from '@prisma/client';

export const verificationSchema = z.object({
  body: z.object({
    status: z.enum([VerificationStatus.PENDING, VerificationStatus.APPROVED, VerificationStatus.REJECTED]),
  })
});

// Either a duration in minutes (1 minute up to 5 years) or indefinite, not both
export const suspendSchema = z.object({
  body: z.object({
    reason: z.string().trim().max(100).nullable().optional(),
    durationMinutes: z.number().int().min(1).max(5 * 365 * 24 * 60).optional(),
    indefinite: z.boolean().optional(),
  }).refine(b => (b.indefinite === true) !== (b.durationMinutes !== undefined), {
    message: 'Send either durationMinutes or indefinite: true',
  })
});

export const documentReviewSchema = z.object({
  body: z.object({
    status: z.enum(['ACCEPTED', 'REUPLOAD']),
    note: z.string().trim().max(200).nullable().optional(),
  })
});

// Percentages are in whole points (15 = +15%); every field is optional
export const pricingSchema = z.object({
  body: z.object({
    certifiedPct: z.number().min(-50).max(100).optional(),
    topRatedPct: z.number().min(-50).max(100).optional(),
    topRatedMinRating: z.number().min(1).max(5).optional(),
    topRatedMinReviews: z.number().int().min(0).max(10_000).optional(),
    newTechPct: z.number().min(-50).max(100).optional(),
    newTechMaxJobs: z.number().int().min(0).max(1_000).optional(),
    maxTotalPct: z.number().min(0).max(200).optional(),
  })
});

export const categorySchema = z.object({
  body: z.object({
    name: z.string().trim().min(2, 'Name must be at least 2 characters'),
    description: z.string().nullable().optional(),
    basePrice: z.number().min(0),
  })
});
