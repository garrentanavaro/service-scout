/** The Express app with every route. index.ts starts it; tests call it directly (supertest). */
import express from 'express';
import cors from 'cors';
import path from 'path';
import { PrismaClient } from '@prisma/client';
import authRoutes from './routes/auth.routes';
import categoryRoutes from './routes/category.routes';
import repairRequestRoutes from './routes/repairRequest.routes';
import bookingRoutes from './routes/booking.routes';
import technicianRoutes from './routes/technician.routes';
import technicianDashboardRoutes from './routes/technicianDashboard.routes';
import uploadRoutes from './routes/upload.routes';
import adminRoutes from './routes/admin.routes';
import favoriteRoutes from './routes/favorite.routes';
import subscriptionRoutes, { planChatRoutes, planRoutes } from './routes/subscription.routes';
import geoRoutes from './routes/geo.routes';
import addressRoutes from './routes/address.routes';
import deviceRoutes from './routes/device.routes';
import { PushService } from './services/push.service';
import { StorageService } from './services/storage.service';
import { waitUntil } from '@vercel/functions';
import { configRoutes, notificationRoutes } from './routes/meta.routes';
import paymentRoutes from './routes/payment.routes';
import { errorHandler } from './middleware/error.middleware';

const app = express();
const prisma = new PrismaClient();

// Behind Vercel's or Render's proxy, so the rate limits see each visitor's address, not the proxy's
if (process.env.VERCEL || process.env.RENDER) app.set('trust proxy', 1);

app.use(cors());
app.use(express.json());

// Whatever a request changed (a booking update, a chat message) goes out to phones right after it
// On Vercel, waitUntil keeps the function alive until the push is out (elsewhere it changes nothing)
app.use((req, res, next) => {
  if (req.method !== 'GET') res.on('finish', () => { waitUntil(PushService.flush()); });
  next();
});

// Serve uploaded photos as static files
// Photos: from the uploads/ folder, or (online) a redirect to the same file in Supabase Storage
app.get('/uploads/:name', (req, res, next) => {
  const remote = StorageService.publicUrl(req.params.name);
  if (remote) return res.redirect(302, remote);
  next();
});
app.use('/uploads', express.static(path.join(__dirname, '../uploads')));

// Routes
app.use('/auth', authRoutes);
app.use('/categories', categoryRoutes);
app.use('/repair-requests', repairRequestRoutes);
app.use('/bookings', bookingRoutes);
app.use('/technician', technicianDashboardRoutes); // TECHNICIAN-only dashboard (Phase 4)
app.use('/technicians', technicianRoutes);         // Public technician matching (Phase 3)
app.use('/upload', uploadRoutes);
app.use('/payments', paymentRoutes);                 // Midtrans notifications (public, signed)
app.use('/favorites', favoriteRoutes);               // CUSTOMER saved technicians
app.use('/addresses', addressRoutes);                // CUSTOMER saved addresses
app.use('/devices', deviceRoutes);                   // Phones that get push notifications
app.use('/plans', planRoutes);                       // Maintenance plans open for sign-up
app.use('/subscriptions', planChatRoutes);           // Plan chat (customer and technician)
app.use('/subscriptions', subscriptionRoutes);       // CUSTOMER maintenance plan
app.use('/config', configRoutes);                   // Business rules the app shows (fee, check fee, limits)
app.use('/notifications', notificationRoutes);       // What the other side did on your bookings
app.use('/geo', geoRoutes);                         // Address search for the map picker (Nominatim proxy)
app.use('/admin', adminRoutes);                    // ADMIN-only management

app.get('/health', async (req, res) => {
  try {
    await prisma.$queryRaw`SELECT 1`;
    res.json({ status: 'Backend OK', db: 'Connected' });
  } catch (error) {
    res.status(500).json({ status: 'Backend Error', db: 'Disconnected', error: String(error) });
  }
});

app.use(errorHandler);

export default app;
