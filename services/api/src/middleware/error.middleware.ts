import { Request, Response, NextFunction } from 'express';

export const errorHandler = (err: any, req: Request, res: Response, next: NextFunction) => {
  console.error('Error:', err);
  
  if (err.name === 'ZodError') {
    return res.status(400).json({
      error: { code: 'VALIDATION_ERROR', message: 'Invalid request data', details: err.errors }
    });
  }
  
  if (err.code === 'INVALID_CREDENTIALS') {
    return res.status(401).json({ error: { code: err.code, message: err.message || 'Invalid credentials' } });
  }

  if (err.code === 'EMAIL_TAKEN' || err.code === 'PHONE_TAKEN' || err.code === 'CONFLICT') {
    return res.status(409).json({ error: { code: err.code, message: err.message || 'Conflict' } });
  }
  
  if (err.code === 'UNAUTHORIZED' || err.name === 'JsonWebTokenError' || err.name === 'TokenExpiredError') {
    return res.status(401).json({ error: { code: 'UNAUTHORIZED', message: 'Unauthorized access' } });
  }
  
  if (err.code === 'ACCOUNT_SUSPENDED') {
    return res.status(403).json({
      error: { code: err.code, message: err.message, suspendedUntil: err.suspendedUntil, indefinite: err.indefinite }
    });
  }

  if (err.code === 'DEMO_READ_ONLY') {
    return res.status(403).json({ error: { code: err.code, message: err.message } });
  }

  if (err.code === 'FORBIDDEN') {
    return res.status(403).json({ error: { code: 'FORBIDDEN', message: 'Forbidden access' } });
  }

  if (err.code === 'BAD_REQUEST') {
    return res.status(400).json({ error: { code: 'BAD_REQUEST', message: err.message || 'Bad Request' } });
  }

  // Midtrans keys missing (503) or Midtrans refused / didn't answer (502)
  // Supabase Storage refused or didn't answer
  if (err.code === 'UPLOAD_FAILED') {
    return res.status(502).json({ error: { code: err.code, message: err.message } });
  }

  if (err.code === 'PAYMENT_UNAVAILABLE' || err.code === 'PAYMENT_PROVIDER_ERROR') {
    return res.status(err.code === 'PAYMENT_UNAVAILABLE' ? 503 : 502).json({ error: { code: err.code, message: err.message } });
  }

  if (err.code === 'TOO_MANY_REQUESTS') {
    return res.status(429).json({ error: { code: err.code, message: err.message } });
  }

  if (err.code === 'GEO_UNAVAILABLE') {
    return res.status(503).json({ error: { code: err.code, message: err.message } });
  }

  if (err.code === 'NOT_FOUND') {
    return res.status(404).json({ error: { code: 'NOT_FOUND', message: err.message || 'Not Found' } });
  }

  console.error('Unhandled Server Error:', err);
  return res.status(500).json({ error: { code: 'INTERNAL_SERVER_ERROR', message: 'Internal server error' } });
};
