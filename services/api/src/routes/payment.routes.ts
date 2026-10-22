import { Router } from 'express';
import { PaymentController } from '../controllers/payment.controller';

const router = Router();

// Midtrans HTTP notification (set this URL as "Payment Notification URL" in the Midtrans dashboard)
router.post('/midtrans/notification', PaymentController.notification);

export default router;
