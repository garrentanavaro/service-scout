import { Router } from 'express';
import { AuthController } from '../controllers/auth.controller';
import { authMiddleware } from '../middleware/auth.middleware';
import { registerSchema, loginSchema, updateMeSchema, changePasswordSchema } from '../validators/auth.validator';

const router = Router();

// Zod validation middleware wrapper
const validate = (schema: any) => (req: any, res: any, next: any) => {
  try {
    schema.parse({ body: req.body, query: req.query, params: req.params });
    next();
  } catch (err) {
    next(err);
  }
};

router.post('/register', validate(registerSchema), AuthController.register);
router.post('/login', validate(loginSchema), AuthController.login);
router.get('/me', authMiddleware, AuthController.getMe);
router.patch('/me', authMiddleware, validate(updateMeSchema), AuthController.updateMe);
router.patch('/password', authMiddleware, validate(changePasswordSchema), AuthController.changePassword);

export default router;
