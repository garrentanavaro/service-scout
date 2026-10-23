import { Router } from 'express';
import { authMiddleware } from '../middleware/auth.middleware';
import { roleMiddleware } from '../middleware/role.middleware';
import { AddressService } from '../services/address.service';
import { createAddressSchema, updateAddressSchema } from '../validators/address.validator';

const router = Router();
const validate = (schema: any) => (req: any, res: any, next: any) => {
  try { schema.parse({ body: req.body }); next(); }
  catch (err) { next(err); }
};

router.use(authMiddleware, roleMiddleware(['CUSTOMER']));
router.get('/', async (req, res, next) => {
  try { res.json(await AddressService.list(req.user.id)); } catch (e) { next(e); }
});
router.post('/', validate(createAddressSchema), async (req, res, next) => {
  try { res.status(201).json(await AddressService.create(req.user.id, req.body)); } catch (e) { next(e); }
});
router.patch('/:id', validate(updateAddressSchema), async (req, res, next) => {
  try { res.json(await AddressService.update(req.user.id, req.params.id, req.body)); } catch (e) { next(e); }
});
router.delete('/:id', async (req, res, next) => {
  try { await AddressService.remove(req.user.id, req.params.id); res.status(204).send(); } catch (e) { next(e); }
});

export default router;
