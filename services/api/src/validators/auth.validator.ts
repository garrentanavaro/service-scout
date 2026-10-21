import { z } from 'zod';
import { Role } from '@prisma/client';

export const registerSchema = z.object({
  body: z.object({
    email: z.string().email(),
    phone: z.string().min(8),
    password: z.string().min(6),
    name: z.string().min(2),
    role: z.enum([Role.CUSTOMER, Role.TECHNICIAN]),
  })
});

export const updateMeSchema = z.object({
  body: z.object({
    name: z.string().trim().min(2).optional(),
    phone: z.string().trim().min(8).optional(),
  })
});

export const changePasswordSchema = z.object({
  body: z.object({
    currentPassword: z.string().min(1),
    newPassword: z.string().min(6),
  })
});

export const loginSchema = z.object({
  body: z.object({
    emailOrPhone: z.string().min(1),
    password: z.string().min(1),
  })
});
