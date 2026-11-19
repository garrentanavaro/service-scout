import { Request, Response, NextFunction } from 'express';
import { SubscriptionService } from '../services/subscription.service';
import { planSchema } from '../validators/subscription.validator';

export class SubscriptionController {
  // CUSTOMER (C15)
  static async plans(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.plans());
    } catch (error) { next(error); }
  }

  static async mine(req: Request, res: Response, next: NextFunction) {
    try {
      res.json({ subscription: await SubscriptionService.mine(req.user.id) });
    } catch (error) { next(error); }
  }

  static async reschedule(req: Request, res: Response, next: NextFunction) {
    try {
      res.json({ subscription: await SubscriptionService.reschedule(req.user.id, req.params.visitId, req.body.scheduledAt) });
    } catch (error) { next(error); }
  }

  static async answerReschedule(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.answerReschedule(req.user.id, req.params.id, req.params.answer === 'accept'));
    } catch (error) { next(error); }
  }

  static async subscribe(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.subscribe(req.user.id, req.body));
    } catch (error) { next(error); }
  }

  static async renew(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.renew(req.user.id, req.params.id));
    } catch (error) { next(error); }
  }

  static async refresh(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.refresh(req.user.id, req.params.id));
    } catch (error) { next(error); }
  }

  // TECHNICIAN (T10)
  static async technicianOverview(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.technicianOverview(req.user.id));
    } catch (error) { next(error); }
  }

  static async visitDetail(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.visitDetail(req.user.id, req.params.id));
    } catch (error) { next(error); }
  }

  static async take(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.take(req.user.id, req.params.subscriptionId));
    } catch (error) { next(error); }
  }

  static async startVisit(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.startVisit(req.user.id, req.params.id));
    } catch (error) { next(error); }
  }

  static async completeVisit(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.completeVisit(req.user.id, req.params.id, req.body.note));
    } catch (error) { next(error); }
  }

  // ADMIN (AD10)
  static async adminPlans(req: Request, res: Response, next: NextFunction) {
    try {
      res.json(await SubscriptionService.adminPlans());
    } catch (error) { next(error); }
  }

  static async savePlan(req: Request, res: Response, next: NextFunction) {
    try {
      // Only the known fields reach the database
      res.json(await SubscriptionService.savePlan(req.params.id ?? null, planSchema.parse({ body: req.body }).body));
    } catch (error) { next(error); }
  }
}
