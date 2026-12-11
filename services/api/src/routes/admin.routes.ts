import { Router } from 'express';
import { AdminController } from '../controllers/admin.controller';
import { PasswordResetService } from '../services/passwordReset.service';
import { SubscriptionController } from '../controllers/subscription.controller';
import { authMiddleware } from '../middleware/auth.middleware';
import { roleMiddleware } from '../middleware/role.middleware';
import { demoReadOnly } from '../middleware/demoReadOnly.middleware';
import { verificationSchema, categorySchema, suspendSchema, documentReviewSchema, pricingSchema } from '../validators/admin.validator';

const router = Router();
const validate = (schema: any) => (req: any, res: any, next: any) => {
  try { schema.parse({ body: req.body }); next(); }
  catch (err) { next(err); }
};

// All routes require ADMIN auth. Online, the published demo admin can only read (see demoReadOnly)
router.use(authMiddleware, roleMiddleware(['ADMIN']), demoReadOnly);

router.get('/technicians', AdminController.getTechnicians);
router.patch('/technicians/:id/verification', validate(verificationSchema), AdminController.setVerification);
router.get('/bookings', AdminController.getBookings);
router.patch('/bookings/:id/cancel', AdminController.cancelBooking);
router.get('/categories', AdminController.getCategories);
router.post('/categories', validate(categorySchema), AdminController.createCategory);
router.patch('/categories/:id', validate(categorySchema), AdminController.updateCategory);
router.get('/users', AdminController.getUsers);
router.get('/users/:id', AdminController.getUser);
router.patch('/users/:id/suspend', validate(suspendSchema), AdminController.suspendUser);
router.patch('/users/:id/lift-suspension', AdminController.liftSuspension);
// AD7: email the user a code to set a new password (same flow and limits as "Forgot password")
router.post('/users/:id/send-password-reset', async (req, res, next) => {
  try { res.json(await PasswordResetService.requestForUser(req.params.id)); } catch (e) { next(e); }
});
router.get('/platform', AdminController.getPlatform);
router.patch('/documents/:id', validate(documentReviewSchema), AdminController.reviewDocument);
router.get('/pricing', AdminController.getPricing);
router.patch('/pricing', validate(pricingSchema), AdminController.updatePricing);
router.get('/plans', SubscriptionController.adminPlans);
router.post('/plans', SubscriptionController.savePlan);
router.patch('/plans/:id', SubscriptionController.savePlan);

export default router;
