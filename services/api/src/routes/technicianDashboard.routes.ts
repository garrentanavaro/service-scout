import { Router } from 'express';
import { TechnicianController } from '../controllers/technician.controller';
import { SubscriptionController } from '../controllers/subscription.controller';
import { visitCompleteSchema } from '../validators/subscription.validator';
import { authMiddleware } from '../middleware/auth.middleware';
import { roleMiddleware } from '../middleware/role.middleware';
import { updateProfileSchema, updateAvailabilitySchema, documentSchema, promotionSchema } from '../validators/technician.validator';

const router = Router();
const validate = (schema: any) => (req: any, res: any, next: any) => {
  try { schema.parse({ body: req.body }); next(); }
  catch (err) { next(err); }
};

// All routes require TECHNICIAN auth
router.use(authMiddleware, roleMiddleware(['TECHNICIAN']));

router.get('/profile', TechnicianController.getProfile);
router.patch('/profile', validate(updateProfileSchema), TechnicianController.updateProfile);
router.patch('/availability', validate(updateAvailabilitySchema), TechnicianController.updateAvailability);
router.get('/bookings', TechnicianController.getBookings);
router.get('/bookings/:id', TechnicianController.getBookingById);
router.get('/earnings', TechnicianController.getEarnings);
router.get('/documents', TechnicianController.getDocuments);
router.put('/documents/:type', validate(documentSchema), TechnicianController.uploadDocument);
router.post('/documents/submit', TechnicianController.submitDocuments);
router.delete('/documents/PORTFOLIO/photos', TechnicianController.removePortfolioPhoto);
router.get('/promotions', TechnicianController.getPromotions);
router.post('/promotions', validate(promotionSchema), TechnicianController.startPromotion);
router.post('/promotions/:id/refresh', TechnicianController.refreshPromotion);
// Maintenance plan visits (T10)
router.get('/plan-visits', SubscriptionController.technicianOverview);
router.get('/plan-visits/:id', SubscriptionController.visitDetail);
router.patch('/plan-visits/:id/start', SubscriptionController.startVisit);
router.patch('/plan-visits/:id/complete', validate(visitCompleteSchema), SubscriptionController.completeVisit);
// The customer asked for a new time: accept or decline
router.patch('/plan-visits/:id/reschedule/:answer(accept|decline)', SubscriptionController.answerReschedule);
router.post('/plans/:subscriptionId/take', SubscriptionController.take);

export default router;
