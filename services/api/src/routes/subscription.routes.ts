import { Router } from 'express';
import { SubscriptionController } from '../controllers/subscription.controller';
import { authMiddleware } from '../middleware/auth.middleware';
import { roleMiddleware } from '../middleware/role.middleware';
import { ChatController } from '../controllers/chat.controller';
import { rescheduleSchema, subscribeSchema } from '../validators/subscription.validator';
import { messageSchema } from '../validators/repairRequest.validator';

const validate = (schema: any) => (req: any, res: any, next: any) => {
  try { schema.parse({ body: req.body }); next(); }
  catch (err) { next(err); }
};

// Maintenance plans open for sign-up (C15)
export const planRoutes = Router();
planRoutes.get('/', authMiddleware, SubscriptionController.plans);

// Chat on a plan, between its customer and its technician (both roles, so before the customer-only routes)
export const planChatRoutes = Router();
planChatRoutes.get('/:id/messages', authMiddleware, ChatController.listPlan);
planChatRoutes.post('/:id/messages', authMiddleware, validate(messageSchema), ChatController.sendPlan);

// The customer's own plan: subscribe (Midtrans), check the payment, see visits, move a visit
const router = Router();
router.use(authMiddleware, roleMiddleware(['CUSTOMER']));
router.get('/me', SubscriptionController.mine);
router.post('/', validate(subscribeSchema), SubscriptionController.subscribe);
router.post('/:id/refresh', SubscriptionController.refresh);
router.post('/:id/renew', SubscriptionController.renew);
router.patch('/visits/:visitId/reschedule', validate(rescheduleSchema), SubscriptionController.reschedule);

export default router;
