import { z } from 'zod';

const fields = {
  label: z.string().trim().min(1, 'Name this address').max(30),
  address: z.string().trim().min(3).max(200),
  note: z.string().trim().max(200).nullable().optional(),
  latitude: z.number().min(-90).max(90),
  longitude: z.number().min(-180).max(180),
  isDefault: z.boolean().optional(),
};

export const createAddressSchema = z.object({ body: z.object(fields) });

// Moving the pin changes both coordinates
export const updateAddressSchema = z.object({
  body: z.object(fields).partial().refine(b => (b.latitude === undefined) === (b.longitude === undefined), {
    message: 'latitude and longitude must be sent together',
  }),
});
