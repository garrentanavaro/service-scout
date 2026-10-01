import { Router } from 'express';
import { TechnicianController } from '../controllers/technician.controller';
import { authMiddleware } from '../middleware/auth.middleware';

const router = Router();

// Public technician profile, shown to customers after matching (any logged-in user)
router.get('/:id', authMiddleware, TechnicianController.getPublicProfile);
router.get('/:id/reviews', authMiddleware, TechnicianController.getReviews);

export default router;
