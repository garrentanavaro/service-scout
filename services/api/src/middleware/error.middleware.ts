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

  if (err.code === 'EMAIL_TAKEN' || err.code === 'PHONE_TAKEN') {
    return res.status(409).json({ error: { code: err.code, message: err.message || 'Conflict' } });
  }
  
  if (err.code === 'UNAUTHORIZED' || err.name === 'JsonWebTokenError' || err.name === 'TokenExpiredError') {
    return res.status(401).json({ error: { code: 'UNAUTHORIZED', message: 'Unauthorized access' } });
  }
  
  if (err.code === 'FORBIDDEN') {
    return res.status(403).json({ error: { code: 'FORBIDDEN', message: 'Forbidden access' } });
  }

  return res.status(500).json({ error: { code: 'INTERNAL_SERVER_ERROR', message: 'Internal server error' } });
};
