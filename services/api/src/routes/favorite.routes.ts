import { Router } from 'express';
import { FavoriteController } from '../controllers/favorite.controller';
import { authMiddleware } from '../middleware/auth.middleware';
import { roleMiddleware } from '../middleware/role.middleware';

const router = Router();

// Saved technicians: the heart on Matches / technician profile, listed under Profile → Saved technicians
router.get('/', authMiddleware, roleMiddleware(['CUSTOMER']), FavoriteController.list);
router.put('/:technicianId', authMiddleware, roleMiddleware(['CUSTOMER']), FavoriteController.save);
router.delete('/:technicianId', authMiddleware, roleMiddleware(['CUSTOMER']), FavoriteController.remove);

export default router;
