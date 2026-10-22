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

export const categorySchema = z.object({
  body: z.object({
    name: z.string().trim().min(2, 'Name must be at least 2 characters'),
    description: z.string().nullable().optional(),
    basePrice: z.number().min(0),
  })
});
