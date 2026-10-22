import { Request, Response, NextFunction } from 'express';
import { AdminService } from '../services/admin.service';
import { pricingSchema } from '../validators/admin.validator';

export class AdminController {
  static async getTechnicians(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.getTechnicians());
    } catch (error) { next(error); }
  }

  static async setVerification(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.setVerification(req.params.id, req.body.status));
    } catch (error) { next(error); }
  }

  static async getBookings(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.getBookings());
    } catch (error) { next(error); }
  }

  static async cancelBooking(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.cancelBooking(req.params.id));
    } catch (error) { next(error); }
  }

  static async getCategories(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.getCategories());
    } catch (error) { next(error); }
  }

  static async createCategory(req: Request, res: Response, next: NextFunction) {
    try {
      res.status(201).json(await AdminService.createCategory(req.body));
    } catch (error) { next(error); }
  }

  static async updateCategory(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.updateCategory(req.params.id, req.body));
    } catch (error) { next(error); }
  }

  static async getUsers(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.getUsers());
    } catch (error) { next(error); }
  }

  static async getUser(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.getUser(req.params.id));
    } catch (error) { next(error); }
  }

  static async suspendUser(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.suspendUser(req.params.id, req.body));
    } catch (error) { next(error); }
  }

  static async liftSuspension(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.liftSuspension(req.params.id));
    } catch (error) { next(error); }
  }

  static async getPlatform(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.getPlatform());
    } catch (error) { next(error); }
  }

  static async reviewDocument(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.reviewDocument(req.params.id, req.body.status, req.body.note));
    } catch (error) { next(error); }
  }

  static async getPricing(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await AdminService.getPricing());
    } catch (error) { next(error); }
  }

  static async updatePricing(req: Request, res: Response, next: NextFunction) {
    try {
      // Only the known fields reach the database
      res.json(await AdminService.updatePricing(pricingSchema.parse({ body: req.body }).body));
    } catch (error) { next(error); }
  }
}
