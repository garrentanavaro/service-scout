import { Router } from 'express';
import { TechnicianController } from '../controllers/technician.controller';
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
router.get('/promotions', TechnicianController.getPromotions);
router.post('/promotions', validate(promotionSchema), TechnicianController.startPromotion);
router.post('/promotions/:id/refresh', TechnicianController.refreshPromotion);

export default router;
