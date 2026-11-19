import { Request, Response, NextFunction } from 'express';
import { TechnicianService } from '../services/technician.service';
import { DocumentService } from '../services/document.service';
import { PromotionService } from '../services/promotion.service';

const DOCUMENT_TYPES = ['ID_CARD', 'CERTIFICATE', 'SELFIE', 'TOOLS', 'PORTFOLIO'] as const;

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

  // VERIFICATION DOCUMENTS (T8)
  static async getDocuments(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await DocumentService.list(req.user.id));
    } catch (error) { next(error); }
  }

  static async uploadDocument(req: Request, res: Response, next: NextFunction) {
    try {
      const type = req.params.type as (typeof DOCUMENT_TYPES)[number];
      if (!DOCUMENT_TYPES.includes(type)) throw { code: 'BAD_REQUEST', message: 'Unknown document type' };
      res.json(await DocumentService.upload(req.user.id, type, req.body.url));
    } catch (error) { next(error); }
  }

  static async removePortfolioPhoto(req: Request, res: Response, next: NextFunction) {
    try {
      const url = String(req.query.url ?? '');
      if (!url) throw { code: 'BAD_REQUEST', message: 'Say which photo to remove' };
      res.json({ document: await DocumentService.removePortfolioPhoto(req.user.id, url) });
    } catch (error) { next(error); }
  }

  static async submitDocuments(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await DocumentService.submit(req.user.id));
    } catch (error) { next(error); }
  }

  // BOOST (T9)
  static async getPromotions(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await PromotionService.overview(req.user.id));
    } catch (error) { next(error); }
  }

  static async startPromotion(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await PromotionService.start(req.user.id, req.body.plan));
    } catch (error) { next(error); }
  }

  static async refreshPromotion(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await PromotionService.refresh(req.user.id, req.params.id));
    } catch (error) { next(error); }
  }
}
