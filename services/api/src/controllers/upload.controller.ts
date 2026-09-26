import { Request, Response, NextFunction } from 'express';

export class UploadController {
  static async uploadPhoto(req: Request, res: Response, next: NextFunction) {
    try {
      if (!req.file) {
        return res.status(400).json({ error: { code: 'NO_FILE', message: 'No file uploaded' } });
      }
      const url = `/uploads/${req.file.filename}`;
      res.json({ url });
    } catch (error) { next(error); }
  }
}
