import { Request, Response, NextFunction } from 'express';
import { PaymentService } from '../services/payment.service';

export class PaymentController {
  static async start(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await PaymentService.start(req.user.id, req.params.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async refresh(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await PaymentService.refresh(req.user, req.params.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  // Called by Midtrans, not the app: no login, the signature proves it
  static async notification(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await PaymentService.handleNotification(req.body);
      res.json(result);
    } catch (error) { next(error); }
  }
}
