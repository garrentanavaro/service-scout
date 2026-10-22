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

  static async createReview(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.createReview(req.user.id, req.params.id, req.body);
      res.status(201).json(result);
    } catch (error) { next(error); }
  }

  static async cancel(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.cancel(req.user.id, req.params.id, req.body?.reason);
      res.json(result);
    } catch (error) { next(error); }
  }

  // TECHNICIAN ACTIONS
  static async accept(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.accept(req.user.id, req.params.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async decline(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.decline(req.user.id, req.params.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async proposeTime(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.proposeTime(req.user.id, req.params.id, req.body.proposedAt);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async onTheWay(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.onTheWay(req.user.id, req.params.id, req.body);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async updateLocation(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.updateLocation(req.user.id, req.params.id, req.body.latitude, req.body.longitude);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async getLocation(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.getLocation(req.user, req.params.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async start(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.start(req.user.id, req.params.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async complete(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.complete(req.user.id, req.params.id, req.body ?? {});
      res.json(result);
    } catch (error) { next(error); }
  }

  // CUSTOMER ACTIONS
  static async acceptProposal(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.acceptProposal(req.user.id, req.params.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async rejectProposal(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.rejectProposal(req.user.id, req.params.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async addExtraCharge(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.addExtraCharge(req.user.id, req.params.id, req.body);
      res.status(201).json(result);
    } catch (error) { next(error); }
  }

  static async approveExtraCharge(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.approveExtraCharge(req.user.id, req.params.id, req.params.chargeId);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async declineExtraCharge(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.declineExtraCharge(req.user.id, req.params.id, req.params.chargeId);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async pay(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.pay(req.user.id, req.params.id, req.body.method);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async closeCheckVisit(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await BookingService.closeCheckVisit(req.user.id, req.params.id);
      res.json(result);
    } catch (error) { next(error); }
  }
}
