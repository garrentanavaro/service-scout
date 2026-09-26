import { Router } from 'express';
import { BookingController } from '../controllers/booking.controller';
import { authMiddleware } from '../middleware/auth.middleware';
import { roleMiddleware } from '../middleware/role.middleware';
import { createBookingSchema } from '../validators/repairRequest.validator';

const router = Router();
const validate = (schema: any) => (req: any, res: any, next: any) => {
  try { schema.parse({ body: req.body }); next(); }
  catch (err) { next(err); }
};

router.post('/', authMiddleware, roleMiddleware(['CUSTOMER']), validate(createBookingSchema), BookingController.create);
router.get('/', authMiddleware, roleMiddleware(['CUSTOMER']), BookingController.getOwn);
router.get('/:id', authMiddleware, BookingController.getById);

export default router;
