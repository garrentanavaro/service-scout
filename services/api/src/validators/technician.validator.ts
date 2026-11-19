import { z } from 'zod';

export const updateProfileSchema = z.object({
  body: z.object({
    bio: z.string().optional(),
    serviceAreas: z.array(z.string()).optional(),
    categoryIds: z.array(z.string().uuid()).optional(),
    // Work location used for distance matching; send both or neither
    latitude: z.number().min(-90).max(90).optional(),
    longitude: z.number().min(-180).max(180).optional()
  }).refine(b => (b.latitude === undefined) === (b.longitude === undefined), {
    message: 'latitude and longitude must be sent together',
  })
});

export const documentSchema = z.object({
  body: z.object({ url: z.string().min(1).max(500) })
});

export const promotionSchema = z.object({
  body: z.object({ plan: z.enum(['WEEK', 'TWO_WEEKS', 'MONTH', 'BADGE']) })
});

export const updateAvailabilitySchema = z.object({
  body: z.object({
    isAvailable: z.boolean()
  })
});
