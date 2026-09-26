import { Router } from 'express';
import { upload } from '../config/upload';
import { UploadController } from '../controllers/upload.controller';
import { authMiddleware } from '../middleware/auth.middleware';
const router = Router();
router.post('/', authMiddleware, upload.single('photo'), UploadController.uploadPhoto);
export default router;
