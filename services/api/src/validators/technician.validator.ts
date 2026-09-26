import { z } from 'zod';

export const updateProfileSchema = z.object({
  body: z.object({
    bio: z.string().optional(),
    serviceAreas: z.array(z.string()).optional(),
    basePrice: z.number().min(0).optional(),
    categoryIds: z.array(z.string().uuid()).optional()
  })
});

export const updateAvailabilitySchema = z.object({
  body: z.object({
    isAvailable: z.boolean()
  })
});
