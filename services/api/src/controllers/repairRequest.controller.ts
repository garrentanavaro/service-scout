import { Request, Response, NextFunction } from 'express';
import { MATCH_RADIUS_KM, RepairRequestService, WIDEN_RADIUS_KM } from '../services/repairRequest.service';

export class RepairRequestController {
  static async create(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await RepairRequestService.create(req.user.id, req.body);
      res.status(201).json(result);
    } catch (error) { next(error); }
  }

  static async getOwn(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await RepairRequestService.getByCustomer(req.user.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async getById(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await RepairRequestService.getById(req.params.id);
      if (!result) return res.status(404).json({ error: { code: 'NOT_FOUND', message: 'Not found' } });
      // Only owner or assigned technician
      const userId = req.user.id;
      const isOwner = result.customer.id === userId;
      const isAssigned = result.bookings?.some((b: any) => b.technicianId === userId);
      if (!isOwner && !isAssigned && req.user.role !== 'ADMIN') {
        return res.status(403).json({ error: { code: 'FORBIDDEN', message: 'Forbidden' } });
      }
      res.json(result);
    } catch (error) { next(error); }
  }

  static async cancel(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await RepairRequestService.cancel(req.params.id, req.user.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async getMatches(req: Request, res: Response, next: NextFunction) {
    try {
      // ?radiusKm= widens the search, never past WIDEN_RADIUS_KM
      const asked = Number(req.query.radiusKm);
      const radiusKm = Number.isFinite(asked) && asked > 0 ? Math.min(asked, WIDEN_RADIUS_KM) : MATCH_RADIUS_KM;
      const matches = await RepairRequestService.getMatches(req.params.id, req.user.id, radiusKm);
      res.json(matches);
    } catch (error) { next(error); }
  }
}
