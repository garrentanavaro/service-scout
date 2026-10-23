import { Router } from 'express';
import { z } from 'zod';
import { authMiddleware } from '../middleware/auth.middleware';
import { GeoService } from '../services/geo.service';

const router = Router();
const lat = z.coerce.number().min(-90).max(90);
const lng = z.coerce.number().min(-180).max(180);

// Map picker (C2): address search and the address under the pin. Logged-in users only.
router.get('/search', authMiddleware, async (req, res, next) => {
  try {
    const q = z.object({ q: z.string().trim().min(3).max(120), lat: lat.optional(), lng: lng.optional() }).parse(req.query);
    res.json(await GeoService.search(q.q, q.lat, q.lng));
  } catch (e) { next(e); }
});

router.get('/reverse', authMiddleware, async (req, res, next) => {
  try {
    const q = z.object({ lat, lng }).parse(req.query);
    res.json(await GeoService.reverse(q.lat, q.lng));
  } catch (e) { next(e); }
});

export default router;
