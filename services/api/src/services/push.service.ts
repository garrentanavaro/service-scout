import fs from 'fs';
import path from 'path';
import { PrismaClient } from '@prisma/client';
import { cert, initializeApp } from 'firebase-admin/app';
import { getMessaging } from 'firebase-admin/messaging';
import { bookingAudiences, planAudiences } from './notificationRules';

const prisma = new PrismaClient();

/** Delivers data to phones; returns the tokens the push service says are dead. */
export interface PushSender {
  send(tokens: string[], data: Record<string, string>): Promise<string[]>;
}

// Older events are history, not news: they are marked as handled without a push
const FRESH_MS = 10 * 60 * 1000;
const BATCH = 50;
const CHAT_PREVIEW = 200;
const DEAD_TOKEN = ['messaging/registration-token-not-registered', 'messaging/invalid-registration-token'];

/**
 * The Firebase key: FIREBASE_SERVICE_ACCOUNT_JSON (the file's contents, for hosts without files such as
 * Vercel), else the file at FIREBASE_SERVICE_ACCOUNT or services/api/firebase-service-account.json.
 */
function serviceAccount(): object | null {
  const json = process.env.FIREBASE_SERVICE_ACCOUNT_JSON?.trim();
  if (json) return JSON.parse(json);
  const file = process.env.FIREBASE_SERVICE_ACCOUNT ?? path.resolve(__dirname, '../../firebase-service-account.json');
  if (!file || !fs.existsSync(file)) return null;
  return JSON.parse(fs.readFileSync(file, 'utf8'));
}

/** Without a Firebase key, push stays off. */
function firebaseSender(): PushSender | null {
  const account = serviceAccount();
  if (!account) return null;
  const app = initializeApp({ credential: cert(account as any) }, 'servicescout');
  return {
    async send(tokens, data) {
      // Data only: the app writes the text from strings.xml, the same way as its notification list
      const result = await getMessaging(app).sendEachForMulticast({ tokens, data, android: { priority: 'high' } });
      return result.responses.flatMap((r, i) => (r.error && DEAD_TOKEN.includes(r.error.code) ? [tokens[i]] : []));
    },
  };
}

export class PushService {
  private static sender: PushSender | null | undefined;
  private static running: Promise<void> | null = null;
  private static again = false;

  private static activeSender() {
    if (this.sender === undefined) this.sender = firebaseSender();
    return this.sender;
  }

  static get enabled() { return this.activeSender() != null; }

  /** Tests pass their own sender; null turns push off. */
  static useSender(sender: PushSender | null) { this.sender = sender; }

  /** Sends [data] to every phone [userId] is logged in on, and forgets the dead ones. */
  static async toUser(userId: string, data: Record<string, string>) {
    const sender = this.activeSender();
    if (!sender) return;
    const devices = await prisma.deviceToken.findMany({ where: { userId }, select: { token: true } });
    if (devices.length === 0) return;
    const dead = await sender.send(devices.map(d => d.token), data);
    if (dead.length > 0) await prisma.deviceToken.deleteMany({ where: { token: { in: dead } } });
  }

  /**
   * Pushes everything new. Runs after each request that changes something (and on a timer as a
   * safety net). Each row is claimed before sending, so it goes out once. Never throws.
   */
  static flush(): Promise<void> {
    if (!this.activeSender()) return Promise.resolve();
    if (this.running) { this.again = true; return this.running; }
    this.running = (async () => {
      do {
        this.again = false;
        await this.drain().catch(e => console.error('[push] could not send', e instanceof Error ? e.message : e));
      } while (this.again);
      this.running = null;
    })();
    return this.running;
  }

  private static async drain() {
    const handled = { pushedAt: new Date() };
    const stale = { pushedAt: null, createdAt: { lt: new Date(Date.now() - FRESH_MS) } };
    await prisma.bookingEvent.updateMany({ where: stale, data: handled });
    await prisma.planVisitEvent.updateMany({ where: stale, data: handled });
    await prisma.message.updateMany({ where: stale, data: handled });
    await this.bookingEvents();
    await this.planEvents();
    await this.messages();
  }

  private static async bookingEvents() {
    const events = await prisma.bookingEvent.findMany({
      where: { pushedAt: null }, orderBy: { createdAt: 'asc' }, take: BATCH,
      include: {
        booking: {
          select: {
            id: true, repairRequestId: true, customerId: true,
            repairRequest: { select: { category: { select: { name: true } } } },
            customer: { select: { name: true } },
            technician: { select: { userId: true, user: { select: { name: true } } } },
          },
        },
      },
    });
    for (const e of events) {
      const { count } = await prisma.bookingEvent.updateMany({ where: { id: e.id, pushedAt: null }, data: { pushedAt: new Date() } });
      if (count === 0) continue;
      const b = e.booking;
      for (const audience of bookingAudiences(e.type, e.actorRole)) {
        const isCustomer = audience === 'CUSTOMER';
        await this.toUser(isCustomer ? b.customerId : b.technician.userId, {
          id: e.id, type: e.type, audience, actorRole: e.actorRole ?? '', createdAt: e.createdAt.toISOString(),
          bookingId: b.id, requestId: b.repairRequestId, categoryName: b.repairRequest.category.name,
          name: isCustomer ? b.technician.user.name : b.customer.name,
        });
      }
    }
  }

  private static async planEvents() {
    const events = await prisma.planVisitEvent.findMany({
      where: { pushedAt: null }, orderBy: { createdAt: 'asc' }, take: BATCH,
      include: {
        visit: {
          select: {
            id: true, number: true, subscriptionId: true,
            subscription: {
              select: {
                customerId: true, visitsTotal: true, plan: { select: { name: true } }, customer: { select: { name: true } },
                technician: { select: { userId: true, user: { select: { name: true } } } },
              },
            },
          },
        },
      },
    });
    for (const e of events) {
      const { count } = await prisma.planVisitEvent.updateMany({ where: { id: e.id, pushedAt: null }, data: { pushedAt: new Date() } });
      if (count === 0) continue;
      const sub = e.visit.subscription;
      for (const audience of planAudiences(e.type, e.actorRole)) {
        const isCustomer = audience === 'CUSTOMER';
        const userId = isCustomer ? sub.customerId : sub.technician?.userId;
        if (!userId) continue;
        await this.toUser(userId, {
          id: e.id, type: `PLAN_${e.type}`, audience, actorRole: e.actorRole, createdAt: e.createdAt.toISOString(),
          visitId: e.visit.id, subscriptionId: e.visit.subscriptionId,
          visitNumber: String(e.visit.number), visitsTotal: String(sub.visitsTotal), categoryName: sub.plan.name,
          name: isCustomer ? sub.technician?.user.name ?? '' : sub.customer.name,
        });
      }
    }
  }

  private static async messages() {
    const messages = await prisma.message.findMany({
      where: { pushedAt: null }, orderBy: { createdAt: 'asc' }, take: BATCH,
      include: {
        sender: { select: { name: true } },
        booking: { select: { customerId: true, repairRequestId: true, technician: { select: { userId: true } } } },
        subscription: { select: { customerId: true, technician: { select: { userId: true } } } },
      },
    });
    for (const m of messages) {
      const { count } = await prisma.message.updateMany({ where: { id: m.id, pushedAt: null }, data: { pushedAt: new Date() } });
      if (count === 0) continue;
      const thread = m.booking ?? m.subscription;
      const technicianId = thread?.technician?.userId;
      if (!thread || !technicianId) continue;
      const fromCustomer = m.senderId === thread.customerId;
      await this.toUser(fromCustomer ? technicianId : thread.customerId, {
        id: m.id, type: 'CHAT', audience: fromCustomer ? 'TECHNICIAN' : 'CUSTOMER', createdAt: m.createdAt.toISOString(),
        ...(m.bookingId && { bookingId: m.bookingId }),
        ...(m.subscriptionId && { subscriptionId: m.subscriptionId }),
        categoryName: '', name: m.sender.name, body: m.content.slice(0, CHAT_PREVIEW),
      });
    }
  }
}
