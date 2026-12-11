import { Router } from 'express';
import { AuthController } from '../controllers/auth.controller';
import { authMiddleware } from '../middleware/auth.middleware';
import { registerSchema, loginSchema, updateMeSchema, changePasswordSchema, forgotPasswordSchema, verifyResetCodeSchema, resetPasswordSchema } from '../validators/auth.validator';
import { PasswordResetService } from '../services/passwordReset.service';
import { authLimiter, passwordResetLimiter } from '../middleware/rateLimit.middleware';
import { demoReadOnly } from '../middleware/demoReadOnly.middleware';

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

router.post('/register', authLimiter, validate(registerSchema), AuthController.register);
router.post('/login', authLimiter, validate(loginSchema), AuthController.login);
router.get('/me', authMiddleware, AuthController.getMe);
router.patch('/me', authMiddleware, validate(updateMeSchema), AuthController.updateMe);
router.patch('/password', authMiddleware, demoReadOnly, validate(changePasswordSchema), AuthController.changePassword);

// Forgot password (A5): email → 6-digit code → new password. No login needed.
router.post('/forgot-password', passwordResetLimiter, validate(forgotPasswordSchema), async (req, res, next) => {
  try { res.json(await PasswordResetService.request(req.body.email)); } catch (e) { next(e); }
});
router.post('/verify-reset-code', passwordResetLimiter, validate(verifyResetCodeSchema), async (req, res, next) => {
  try { res.json(await PasswordResetService.verify(req.body.email, req.body.code)); } catch (e) { next(e); }
});
router.post('/reset-password', passwordResetLimiter, validate(resetPasswordSchema), async (req, res, next) => {
  try { res.json(await PasswordResetService.reset(req.body.resetToken, req.body.newPassword)); } catch (e) { next(e); }
});

export default router;
