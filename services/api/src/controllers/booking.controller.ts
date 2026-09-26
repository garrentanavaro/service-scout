import { Request, Response, NextFunction } from 'express';
import { BookingService } from '../services/booking.service';

export class BookingController {
  static async create(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.create(req.user.id, req.body);
      res.status(201).json(result);
    } catch (error) { next(error); }
  }

  static async getOwn(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.getByCustomer(req.user.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async getById(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.getById(req.params.id);
      if (!result) return res.status(404).json({ error: { code: 'NOT_FOUND', message: 'Not found' } });
      res.json(result);
    } catch (error) { next(error); }
  }
}
