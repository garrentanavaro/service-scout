import { Router } from 'express';
import { PrismaClient } from '@prisma/client';
import { z } from 'zod';
import { authMiddleware } from '../middleware/auth.middleware';

const prisma = new PrismaClient();
const deviceSchema = z.object({ token: z.string().trim().min(20).max(4096) });

// The phones a user is logged in on, for push notifications
const router = Router();
router.use(authMiddleware);

// One phone, one owner: logging in as someone else moves the token to them
router.post('/', async (req, res, next) => {
  try {
    const { token } = deviceSchema.parse(req.body);
    await prisma.deviceToken.upsert({ where: { token }, create: { token, userId: req.user.id }, update: { userId: req.user.id } });
    res.status(204).send();
  } catch (e) { next(e); }
});

// On logout, so the phone stops getting this account's updates
router.delete('/:token', async (req, res, next) => {
  try {
    await prisma.deviceToken.deleteMany({ where: { token: req.params.token, userId: req.user.id } });
    res.status(204).send();
  } catch (e) { next(e); }
});

export default router;
