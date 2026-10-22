import { Request, Response, NextFunction } from 'express';
import { TechnicianService } from '../services/technician.service';

export class TechnicianController {
  // PUBLIC (customer-facing)
  static async getPublicProfile(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await TechnicianService.getById(req.params.id, req.user.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async getReviews(req: Request, res: Response, next: NextFunction) {
    try {
      const page = Math.max(1, Number(req.query.page) || 1);
      const limit = Math.min(50, Math.max(1, Number(req.query.limit) || 10));
      const result = await TechnicianService.getReviews(req.params.id, page, limit);
      res.json(result);
    } catch (error) { next(error); }
  }

  // TECHNICIAN DASHBOARD
  static async getProfile(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await TechnicianService.getProfile(req.user.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async updateProfile(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await TechnicianService.updateProfile(req.user.id, req.body);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async updateAvailability(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await TechnicianService.updateAvailability(req.user.id, req.body.isAvailable);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async getBookings(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await TechnicianService.getBookings(req.user.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async getBookingById(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await TechnicianService.getBookingById(req.user.id, req.params.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async getEarnings(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await TechnicianService.getEarnings(req.user.id);
      res.json(result);
    } catch (error) { next(error); }
  }
}
