import { Request, Response, NextFunction } from 'express';
import { ChatService } from '../services/chat.service';

export class ChatController {
  static async list(req: Request, res: Response, next: NextFunction) {
    try {
      const after = typeof req.query.after === 'string' ? req.query.after : undefined;
      const result = await ChatService.list(req.user, req.params.id, after);
      res.json(result);
    } catch (error) { next(error); }
  }

  static async send(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await ChatService.send(req.user, req.params.id, req.body.content);
      res.status(201).json(result);
    } catch (error) { next(error); }
  }
}
