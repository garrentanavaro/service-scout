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
    // A photo uploaded through /upload, or null to remove it. Only our own uploads, so no outside image is shown to others
    avatarUrl: z.string().regex(/^\/uploads\/[\w.-]+$/, 'Upload the photo first').max(200).nullable().optional(),
  })
});

export const changePasswordSchema = z.object({
  body: z.object({
    currentPassword: z.string().min(1),
    newPassword: z.string().min(6),
  })
});

export const forgotPasswordSchema = z.object({
  body: z.object({ email: z.string().trim().email('Enter a valid email') })
});

export const verifyResetCodeSchema = z.object({
  body: z.object({
    email: z.string().trim().email(),
    code: z.string().regex(/^\d{6}$/, 'Enter the 6-digit code'),
  })
});

export const resetPasswordSchema = z.object({
  body: z.object({
    resetToken: z.string().min(10),
    newPassword: z.string().min(6, 'Use at least 6 characters'),
  })
});

export const loginSchema = z.object({
  body: z.object({
    emailOrPhone: z.string().min(1),
    password: z.string().min(1),
  })
});
