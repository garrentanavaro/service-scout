import { Request, Response, NextFunction } from 'express';

/** Test accounts from prisma/seed.ts. Their password is in the README, like the demo accounts'. */
const PUBLIC_TEST_EMAILS = new Set([
  'customer@servicescout.com',
  'technician@servicescout.com',
  'admin@servicescout.com',
]);

/** Accounts whose password anyone can read in this public repo (seed.ts and seed-demo.ts). */
export const isPublicDemoAccount = (email?: string | null) => {
  if (!email) return false;
  const normalized = email.trim().toLowerCase();
  return normalized.endsWith('@demo.servicescout.id') || PUBLIC_TEST_EMAILS.has(normalized);
};

/**
 * Online (Vercel or Render) these shared accounts may look around but not change anything that
 * other visitors rely on, so nobody can use the published admin password to suspend users, change
 * prices, or lock the demo by changing its password. Locally nothing changes. To demo admin actions
 * on a deployment, set ALLOW_DEMO_ADMIN_WRITES=true there.
 */
const demoWritesBlocked = () =>
  (!!process.env.VERCEL || !!process.env.RENDER) && process.env.ALLOW_DEMO_ADMIN_WRITES !== 'true';

export const demoReadOnly = (req: Request, res: Response, next: NextFunction) => {
  if (req.method !== 'GET' && demoWritesBlocked() && isPublicDemoAccount(req.user?.email)) {
    return next({
      code: 'DEMO_READ_ONLY',
      message: 'This is a shared demo account, so it can look around but not make changes online.',
    });
  }
  next();
};
