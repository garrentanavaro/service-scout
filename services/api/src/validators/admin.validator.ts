import { z } from 'zod';
import { VerificationStatus } from '@prisma/client';

export const verificationSchema = z.object({
  body: z.object({
    status: z.enum([VerificationStatus.PENDING, VerificationStatus.APPROVED, VerificationStatus.REJECTED]),
  })
});

export const categorySchema = z.object({
  body: z.object({
    name: z.string().trim().min(2, 'Name must be at least 2 characters'),
    description: z.string().nullable().optional(),
    basePrice: z.number().min(0),
  })
});
