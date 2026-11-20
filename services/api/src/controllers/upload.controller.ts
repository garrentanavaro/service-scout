import { Request, Response, NextFunction } from 'express';
import { uploadName } from '../config/upload';
import { StorageService } from '../services/storage.service';

export class UploadController {
  static async uploadPhoto(req: Request, res: Response, next: NextFunction) {
    try {
      if (!req.file) {
        return res.status(400).json({ error: { code: 'NO_FILE', message: 'No file uploaded' } });
      }
      const url = await StorageService.save(uploadName(req.file.originalname), req.file.buffer, req.file.mimetype);
      res.json({ url });
    } catch (error) { next(error); }
  }
}
