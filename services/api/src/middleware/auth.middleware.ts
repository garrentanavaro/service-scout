import { Request, Response, NextFunction } from 'express';
import { verifyToken } from '../utils/jwt';
import { PrismaClient } from '@prisma/client';
import { isSuspended, suspendedError } from '../utils/suspension';

const prisma = new PrismaClient();

// Extend Request type to include user
declare global {
  namespace Express {
    interface Request {
      user?: any;
    }
  }
}

export const authMiddleware = async (req: Request, res: Response, next: NextFunction) => {
  try {
    const authHeader = req.headers.authorization;
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
      throw { code: 'UNAUTHORIZED' };
    }

    const token = authHeader.split(' ')[1];
    const decoded = verifyToken(token);

    const user = await prisma.user.findUnique({
      where: { id: decoded.userId },
      select: { id: true, email: true, phone: true, name: true, role: true, avatarUrl: true, suspendedUntil: true, suspendedIndefinitely: true }
    });

    if (!user) {
      throw { code: 'UNAUTHORIZED' };
    }
    // A suspended account is locked out of every endpoint, not just login
    if (isSuspended(user)) throw suspendedError(user);

    const { suspendedUntil, suspendedIndefinitely, ...publicUser } = user;
    req.user = publicUser;
    next();
  } catch (error) {
    next(error);
  }
};
