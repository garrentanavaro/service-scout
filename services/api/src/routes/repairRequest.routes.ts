import { Router } from 'express';
import { RepairRequestController } from '../controllers/repairRequest.controller';
import { authMiddleware } from '../middleware/auth.middleware';
import { roleMiddleware } from '../middleware/role.middleware';
import { createRepairRequestSchema } from '../validators/repairRequest.validator';

const router = Router();
const validate = (schema: any) => (req: any, res: any, next: any) => {
  try { schema.parse({ body: req.body }); next(); }
  catch (err) { next(err); }
};

router.post('/', authMiddleware, roleMiddleware(['CUSTOMER']), validate(createRepairRequestSchema), RepairRequestController.create);
router.get('/', authMiddleware, roleMiddleware(['CUSTOMER']), RepairRequestController.getOwn);
router.get('/:id', authMiddleware, RepairRequestController.getById);
router.patch('/:id/cancel', authMiddleware, roleMiddleware(['CUSTOMER']), RepairRequestController.cancel);
router.get('/:id/matches', authMiddleware, roleMiddleware(['CUSTOMER']), RepairRequestController.getMatches);

export default router;
