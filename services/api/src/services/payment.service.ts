import { PrismaClient, Payment } from '@prisma/client';
import { bookingInclude } from './booking.service';
import { createSnapTransaction, getStatus, isConfigured, isProduction, isValidSignature, methodOf, resultOf } from '../utils/midtrans';
import { PromotionService } from './promotion.service';
import { SubscriptionService } from './subscription.service';
const prisma = new PrismaClient();

// A Snap payment page stays valid for 24 hours; reuse it a little less than that
const REUSE_PAGE_MS = 20 * 60 * 60 * 1000;

export class PaymentService {
  /**
   * Starts (or resumes) the Midtrans payment for a completed or stopped booking and returns the
   * Snap page to open. The booking only becomes PAID once Midtrans reports the transaction.
   */
  static async start(customerId: string, bookingId: string) {
    const booking = await prisma.booking.findUnique({
      where: { id: bookingId },
      include: { customer: true, payment: true, repairRequest: { include: { category: true } } },
    });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.customerId !== customerId) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    if (booking.status !== 'COMPLETED' && booking.status !== 'STOPPED') {
      throw { code: 'BAD_REQUEST', message: 'You can pay once the job is done' };
    }
    if (booking.paymentStatus === 'PAID') throw { code: 'CONFLICT', message: 'This booking is already paid' };
    if (!isConfigured()) throw { code: 'PAYMENT_UNAVAILABLE', message: 'Payments are not set up on the server yet' };

    const amount = Math.round(booking.totalPrice);
    const open = booking.payment;
    // The same page can be opened again until it expires, as long as the amount hasn't changed
    if (open && open.status === 'PENDING' && open.provider === 'MIDTRANS' && open.redirectUrl
      && open.amount === amount && Date.now() - open.updatedAt.getTime() < REUSE_PAGE_MS) {
      return this.session(open);
    }

    const orderId = `SS-${booking.id.slice(0, 8)}-${Date.now()}`;
    const itemName = booking.status === 'STOPPED'
      ? `Visit & check fee · ${booking.repairRequest.category.name}`
      : `${booking.repairRequest.category.name} repair`;
    const snap = await createSnapTransaction({
      orderId,
      amount,
      itemName,
      customer: { name: booking.customer.name, email: booking.customer.email, phone: booking.customer.phone },
    });
    const data = { provider: 'MIDTRANS', orderId, amount, status: 'PENDING' as const, redirectUrl: snap.redirect_url, method: null, paidAt: null };
    const payment = await prisma.payment.upsert({
      where: { bookingId },
      create: { bookingId, ...data },
      update: data,
    });
    return this.session(payment);
  }

  private static session(payment: Payment) {
    return { orderId: payment.orderId, redirectUrl: payment.redirectUrl, sandbox: !isProduction() };
  }

  /** Asks Midtrans how the booking's payment is doing and saves the answer (for apps without a webhook). */
  static async refresh(user: { id: string }, bookingId: string) {
    const booking = await prisma.booking.findUnique({ where: { id: bookingId }, include: { payment: true, technician: { select: { userId: true } } } });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.customerId !== user.id && booking.technician.userId !== user.id) throw { code: 'FORBIDDEN', message: 'Not your booking' };
    const payment = booking.payment;
    if (payment && payment.provider === 'MIDTRANS' && payment.status === 'PENDING' && isConfigured()) {
      await this.apply(payment, await getStatus(payment.orderId));
    }
    return prisma.booking.findUnique({ where: { id: bookingId }, include: bookingInclude });
  }

  /**
   * Midtrans HTTP notification. The signature is checked, then the status is read back from
   * Midtrans itself so a forged body can't mark anything paid.
   */
  static async handleNotification(body: any) {
    if (!isValidSignature(body)) throw { code: 'FORBIDDEN', message: 'Invalid signature' };
    // Profile boosts use their own order ids
    if (String(body.order_id).startsWith('PR-')) {
      await PromotionService.handleOrder(body.order_id);
      return { ok: true };
    }
    // Maintenance plans too
    if (String(body.order_id).startsWith('PL-')) {
      await SubscriptionService.handleOrder(body.order_id);
      return { ok: true };
    }
    const payment = await prisma.payment.findUnique({ where: { orderId: body.order_id } });
    if (!payment) return { ok: true }; // not ours (e.g. a Midtrans dashboard test)
    await this.apply(payment, await getStatus(payment.orderId));
    return { ok: true };
  }

  /**
   * Saves a Midtrans status. PAID is final; a failed or expired page can be retried with a new order.
   * A refresh and a webhook can arrive together, so only the call that moves the row off PENDING
   * marks the booking paid (one PAID event).
   */
  private static async apply(payment: Payment, status: any) {
    if (payment.status === 'PAID' || status?.order_id !== payment.orderId) return;
    const result = resultOf(status);
    if (result === 'PAID') {
      await prisma.$transaction(async tx => {
        const { count } = await tx.payment.updateMany({
          where: { id: payment.id, orderId: payment.orderId, status: { not: 'PAID' } },
          data: { status: 'PAID', method: methodOf(status.payment_type), paidAt: new Date() },
        });
        if (count === 0) return;
        await tx.booking.update({
          where: { id: payment.bookingId },
          data: { paymentStatus: 'PAID', events: { create: { type: 'PAID', actorRole: 'CUSTOMER' } } },
        });
      });
    } else if (result === 'FAILED') {
      await prisma.payment.updateMany({ where: { id: payment.id, orderId: payment.orderId, status: 'PENDING' }, data: { status: 'FAILED' } });
    }
  }
}
