import { Router } from 'express';
import { TechnicianController } from '../controllers/technician.controller';
const router = Router();
router.get('/:id', TechnicianController.getById);
router.get('/:id/reviews', TechnicianController.getReviews);
export default router;
