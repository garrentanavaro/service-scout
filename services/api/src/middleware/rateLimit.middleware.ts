import rateLimit from 'express-rate-limit';

// The test suite logs in hundreds of times from one address, so the limits stay off under Vitest
const skipInTests = () => !!process.env.VITEST;

const tooMany = (message: string) => ({ error: { code: 'TOO_MANY_REQUESTS', message } });

/**
 * Login and sign-up: at most 20 failed attempts per address every 15 minutes, which stops password
 * guessing. Successful requests don't count, so a normal user never notices.
 */
export const authLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 20,
  skipSuccessfulRequests: true,
  standardHeaders: 'draft-8',
  legacyHeaders: false,
  skip: skipInTests,
  message: tooMany('Too many attempts. Please try again in 15 minutes.'),
});

/**
 * Forgot password: every request counts (each one can send an email), at most 10 per address
 * every 15 minutes. The code itself already locks after 5 wrong tries.
 */
export const passwordResetLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 10,
  standardHeaders: 'draft-8',
  legacyHeaders: false,
  skip: skipInTests,
  message: tooMany('Too many password reset requests. Please try again in 15 minutes.'),
});
