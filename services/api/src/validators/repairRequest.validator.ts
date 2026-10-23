import { z } from 'zod';

export const createRepairRequestSchema = z.object({
  body: z.object({
    categoryId: z.string().uuid(),
    description: z.string().min(10, 'Description must be at least 10 characters'),
    photoUrl: z.string().optional(),
    latitude: z.number(),
    longitude: z.number(),
    // From the map picker; both optional (older app versions only send coordinates)
    address: z.string().trim().max(200).nullable().optional(),
    addressNote: z.string().trim().max(200).nullable().optional(),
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

const latitude = z.number().min(-90).max(90);
const longitude = z.number().min(-180).max(180);

export const locationSchema = z.object({
  body: z.object({ latitude, longitude })
});

// "On the way" can carry the first location fix
export const onTheWaySchema = z.object({
  body: z.object({ latitude: latitude.nullable().optional(), longitude: longitude.nullable().optional() }).optional()
});

export const completeSchema = z.object({
  body: z.object({
    work: z.array(z.string().trim().min(1).max(80)).max(10).optional(),
    note: z.string().trim().max(500).nullable().optional(),
    photos: z.array(z.object({
      url: z.string().min(1),
      label: z.enum(['BEFORE', 'AFTER']).nullable().optional(),
    })).max(6).optional(),
  }).optional()
});

export const extraChargeSchema = z.object({
  body: z.object({
    item: z.string().trim().min(2).max(80),
    amount: z.number().int().min(1_000).max(10_000_000),
    required: z.boolean(),
    note: z.string().trim().max(200).nullable().optional(),
  })
});

export const messageSchema = z.object({
  body: z.object({ content: z.string().trim().min(1).max(1000) })
});

export const proposeTimeSchema = z.object({
  body: z.object({
    proposedAt: z.string().datetime().refine(val => new Date(val) > new Date(), {
      message: 'proposedAt must be in the future',
    }),
  })
});
