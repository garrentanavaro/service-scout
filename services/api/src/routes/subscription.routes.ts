import { Router } from 'express';
import { SubscriptionController } from '../controllers/subscription.controller';
import { authMiddleware } from '../middleware/auth.middleware';
import { roleMiddleware } from '../middleware/role.middleware';
import { subscribeSchema } from '../validators/subscription.validator';

const validate = (schema: any) => (req: any, res: any, next: any) => {
  try { schema.parse({ body: req.body }); next(); }
  catch (err) { next(err); }
};

// Maintenance plans open for sign-up (C15)
export const planRoutes = Router();
planRoutes.get('/', authMiddleware, SubscriptionController.plans);

// The customer's own plan: subscribe (Midtrans), check the payment, see visits
const router = Router();
router.use(authMiddleware, roleMiddleware(['CUSTOMER']));
router.get('/me', SubscriptionController.mine);
router.post('/', validate(subscribeSchema), SubscriptionController.subscribe);
router.post('/:id/refresh', SubscriptionController.refresh);

export default router;
