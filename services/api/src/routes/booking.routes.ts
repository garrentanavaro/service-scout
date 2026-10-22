import { Router } from 'express';
import { BookingController } from '../controllers/booking.controller';
import { ChatController } from '../controllers/chat.controller';
import { PaymentController } from '../controllers/payment.controller';
import { authMiddleware } from '../middleware/auth.middleware';
import { roleMiddleware } from '../middleware/role.middleware';
import { cancelBookingSchema, completeSchema, createBookingSchema, extraChargeSchema, locationSchema, messageSchema, onTheWaySchema, proposeTimeSchema, reviewSchema } from '../validators/repairRequest.validator';

const router = Router();
const validate = (schema: any) => (req: any, res: any, next: any) => {
  try { schema.parse({ body: req.body }); next(); }
  catch (err) { next(err); }
};

// Customer actions
router.post('/', authMiddleware, roleMiddleware(['CUSTOMER']), validate(createBookingSchema), BookingController.create);
router.get('/', authMiddleware, roleMiddleware(['CUSTOMER']), BookingController.getOwn);
router.patch('/:id/cancel', authMiddleware, roleMiddleware(['CUSTOMER']), validate(cancelBookingSchema), BookingController.cancel);
router.patch('/:id/accept-proposal', authMiddleware, roleMiddleware(['CUSTOMER']), BookingController.acceptProposal);
router.patch('/:id/reject-proposal', authMiddleware, roleMiddleware(['CUSTOMER']), BookingController.rejectProposal);
router.post('/:id/review', authMiddleware, roleMiddleware(['CUSTOMER']), validate(reviewSchema), BookingController.createReview);
router.patch('/:id/extra-charges/:chargeId/approve', authMiddleware, roleMiddleware(['CUSTOMER']), BookingController.approveExtraCharge);
router.patch('/:id/extra-charges/:chargeId/decline', authMiddleware, roleMiddleware(['CUSTOMER']), BookingController.declineExtraCharge);
// Midtrans: start (or reopen) the payment page; refresh asks Midtrans for the latest status
router.post('/:id/pay', authMiddleware, roleMiddleware(['CUSTOMER']), PaymentController.start);
router.post('/:id/pay/refresh', authMiddleware, PaymentController.refresh);

// Technician actions
router.patch('/:id/accept', authMiddleware, roleMiddleware(['TECHNICIAN']), BookingController.accept);
router.patch('/:id/decline', authMiddleware, roleMiddleware(['TECHNICIAN']), BookingController.decline);
router.patch('/:id/propose-time', authMiddleware, roleMiddleware(['TECHNICIAN']), validate(proposeTimeSchema), BookingController.proposeTime);
router.patch('/:id/on-the-way', authMiddleware, roleMiddleware(['TECHNICIAN']), validate(onTheWaySchema), BookingController.onTheWay);
router.patch('/:id/location', authMiddleware, roleMiddleware(['TECHNICIAN']), validate(locationSchema), BookingController.updateLocation);
router.patch('/:id/start', authMiddleware, roleMiddleware(['TECHNICIAN']), BookingController.start);
router.patch('/:id/complete', authMiddleware, roleMiddleware(['TECHNICIAN']), validate(completeSchema), BookingController.complete);
router.post('/:id/extra-charges', authMiddleware, roleMiddleware(['TECHNICIAN']), validate(extraChargeSchema), BookingController.addExtraCharge);
router.patch('/:id/close-check', authMiddleware, roleMiddleware(['TECHNICIAN']), BookingController.closeCheckVisit);

// Shared
router.get('/:id/location', authMiddleware, BookingController.getLocation);
// Chat between the booking's customer and technician
router.get('/:id/messages', authMiddleware, ChatController.list);
router.post('/:id/messages', authMiddleware, validate(messageSchema), ChatController.send);
router.get('/:id', authMiddleware, BookingController.getById);

export default router;
