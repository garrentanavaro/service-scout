import { Request, Response, NextFunction } from 'express';
import { TechnicianService } from '../services/technician.service';

export class TechnicianController {
  static async getById(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await TechnicianService.getById(req.params.id);
      if (!result) return res.status(404).json({ error: { code: 'NOT_FOUND', message: 'Technician not found' } });
      res.json(result);
    } catch (error) { next(error); }
  }

  static async getReviews(req: Request, res: Response, next: NextFunction) {
    try {
      const page = parseInt(req.query.page as string) || 1;
      const result = await TechnicianService.getReviews(req.params.id, page);
      res.json(result);
    } catch (error) { next(error); }
  }
}
