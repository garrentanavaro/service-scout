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

  /** Messages oldest first; with [after] (ISO time) only newer ones, for polling. */
  static async list(user: ChatUser, bookingId: string, after?: string) {
    const booking = await this.participantBooking(user, bookingId);
    const since = after ? new Date(after) : null;
    const messages = await prisma.message.findMany({
      where: { bookingId, ...(since && !isNaN(since.getTime()) ? { createdAt: { gt: since } } : {}) },
      orderBy: { createdAt: 'asc' },
      take: PAGE,
    });
    return { canSend: CHAT_OPEN.includes(booking.status), messages: messages.map(m => this.view(user.id, m)) };
  }

  static async send(user: ChatUser, bookingId: string, content: string) {
    const booking = await this.participantBooking(user, bookingId);
    if (!CHAT_OPEN.includes(booking.status)) throw { code: 'BAD_REQUEST', message: 'Chat is closed for this booking' };
    const message = await prisma.message.create({ data: { bookingId, senderId: user.id, content: content.trim() } });
    return this.view(user.id, message);
  }
}
