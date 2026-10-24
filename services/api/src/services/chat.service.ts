import { PrismaClient } from '@prisma/client';
const prisma = new PrismaClient();

// The customer and technician can write to each other from the confirmed visit until the job ends.
// Afterwards the conversation stays readable.
const CHAT_OPEN = ['SCHEDULED', 'ON_THE_WAY', 'IN_PROGRESS'];
const PAGE = 200;

type ChatUser = { id: string };

export class ChatService {
  /** The booking, if [user] is its customer or its technician. */
  private static async participantBooking(user: ChatUser, bookingId: string) {
    const booking = await prisma.booking.findUnique({
      where: { id: bookingId },
      include: { technician: { select: { userId: true } } },
    });
    if (!booking) throw { code: 'NOT_FOUND', message: 'Booking not found' };
    if (booking.customerId !== user.id && booking.technician.userId !== user.id) {
      throw { code: 'FORBIDDEN', message: 'Not your booking' };
    }
    return booking;
  }

  private static view(userId: string, m: { id: string; senderId: string; content: string; createdAt: Date }) {
    return { id: m.id, senderId: m.senderId, content: m.content, createdAt: m.createdAt, mine: m.senderId === userId };
  }

  /**
   * The plan, if [user] is its customer or its technician. Its chat is open while the plan is active
   * and has a technician; afterwards it stays readable.
   */
  private static async participantPlan(user: ChatUser, subscriptionId: string) {
    const sub = await prisma.customerSubscription.findUnique({
      where: { id: subscriptionId },
      include: { technician: { select: { userId: true } } },
    });
    if (!sub) throw { code: 'NOT_FOUND', message: 'Plan not found' };
    if (sub.customerId !== user.id && sub.technician?.userId !== user.id) throw { code: 'FORBIDDEN', message: 'Not your plan' };
    return { open: sub.status === 'ACTIVE' && sub.technicianId != null };
  }

  private static since(after?: string) {
    const since = after ? new Date(after) : null;
    return since && !isNaN(since.getTime()) ? { createdAt: { gt: since } } : {};
  }

  /** Messages oldest first; with [after] (ISO time) only newer ones, for polling. */
  static async list(user: ChatUser, bookingId: string, after?: string) {
    const booking = await this.participantBooking(user, bookingId);
    const messages = await prisma.message.findMany({ where: { bookingId, ...this.since(after) }, orderBy: { createdAt: 'asc' }, take: PAGE });
    return { canSend: CHAT_OPEN.includes(booking.status), messages: messages.map(m => this.view(user.id, m)) };
  }

  static async send(user: ChatUser, bookingId: string, content: string) {
    const booking = await this.participantBooking(user, bookingId);
    if (!CHAT_OPEN.includes(booking.status)) throw { code: 'BAD_REQUEST', message: 'Chat is closed for this booking' };
    const message = await prisma.message.create({ data: { bookingId, senderId: user.id, content: content.trim() } });
    return this.view(user.id, message);
  }

  static async listPlan(user: ChatUser, subscriptionId: string, after?: string) {
    const plan = await this.participantPlan(user, subscriptionId);
    const messages = await prisma.message.findMany({ where: { subscriptionId, ...this.since(after) }, orderBy: { createdAt: 'asc' }, take: PAGE });
    return { canSend: plan.open, messages: messages.map(m => this.view(user.id, m)) };
  }

  static async sendPlan(user: ChatUser, subscriptionId: string, content: string) {
    const plan = await this.participantPlan(user, subscriptionId);
    if (!plan.open) throw { code: 'BAD_REQUEST', message: 'Chat is closed for this plan' };
    const message = await prisma.message.create({ data: { subscriptionId, senderId: user.id, content: content.trim() } });
    return this.view(user.id, message);
  }
}
