import { Request, Response, NextFunction } from 'express';
import { FavoriteService } from '../services/favorite.service';

export class FavoriteController {
  static async list(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await FavoriteService.list(req.user.id);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async save(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await FavoriteService.save(req.user.id, req.params.technicianId);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async remove(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await FavoriteService.remove(req.user.id, req.params.technicianId);
      res.json(result);
    } catch (error) { next(error); }
  }
}
