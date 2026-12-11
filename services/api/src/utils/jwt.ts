import * as jwt from 'jsonwebtoken';

export interface JwtPayload {
  userId: string;
  role: string;
}

/**
 * The secret every token is signed with. There is deliberately no fallback: with a default value,
 * anyone who reads this public repo could sign their own tokens (an admin one included) on a
 * deployment that forgot to set JWT_SECRET. Missing means login fails loudly instead.
 */
export const getJwtSecret = (): string => {
  const secret = process.env.JWT_SECRET;
  if (!secret) throw new Error('JWT_SECRET is not set. Add a long random value to the environment (.env locally, Environment Variables on Vercel).');
  return secret;
};

export const generateToken = (payload: JwtPayload): string => {
  return jwt.sign(payload, getJwtSecret(), { expiresIn: '7d' });
};

export const verifyToken = (token: string): JwtPayload => {
  return jwt.verify(token, getJwtSecret()) as JwtPayload;
};
