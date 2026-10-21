import { z } from 'zod';

export const createRepairRequestSchema = z.object({
  body: z.object({
    categoryId: z.string().uuid(),
    description: z.string().min(10, 'Description must be at least 10 characters'),
    photoUrl: z.string().optional(),
    latitude: z.number(),
    longitude: z.number(),
  })
});

export const createBookingSchema = z.object({
  body: z.object({
    repairRequestId: z.string().uuid('repairRequestId must be a valid UUID'),
    technicianId: z.string().uuid('technicianId must be a valid UUID'),
    scheduledAt: z.string().datetime().refine(val => new Date(val) > new Date(), {
      message: 'scheduledAt must be in the future',
    }),
  })
});

export const reviewSchema = z.object({
  body: z.object({
    rating: z.number().int().min(1).max(5),
    comment: z.string().trim().max(500).nullable().optional(),
  })
});

export const cancelBookingSchema = z.object({
  body: z.object({
    reason: z.string().trim().max(200).nullable().optional(),
  }).optional()
});

export const proposeTimeSchema = z.object({
  body: z.object({
    proposedAt: z.string().datetime().refine(val => new Date(val) > new Date(), {
      message: 'proposedAt must be in the future',
    }),
  })
});
