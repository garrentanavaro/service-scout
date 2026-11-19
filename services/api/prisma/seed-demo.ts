/**
 * Demo data that follows the Figma story, so a presentation can start right away:
 *   npm run seed:demo
 *
 * Only touches accounts ending in @demo.servicescout.id (password: demo1234). Running it again
 * deletes those accounts with everything they own and builds them fresh, with dates relative to now.
 * The categories, pricing rules and plans from the migrations are reused.
 *
 *   Customer   rina@demo.servicescout.id   bookings in every state, a Family plan, a saved technician, Home and Office addresses
 *   Technician budi@demo.servicescout.id   certified, top rated (25 reviews), new request waiting
 *   Technician andi@demo.servicescout.id   promoted (boost running)
 *   Admin      admin@demo.servicescout.id  technicians to verify, a suspended account, revenue
 */
import { PrismaClient, Prisma } from '@prisma/client';
import * as bcrypt from 'bcrypt';
import { PricingService } from '../src/services/pricing.service';

const prisma = new PrismaClient();
const DOMAIN = '@demo.servicescout.id';
const PASSWORD = 'demo1234';
const HOUR = 60 * 60 * 1000;
const DAY = 24 * HOUR;
// No booking fee: what the customer pays is the technician's price; plan visits pay 88% of the plan's price per visit (12% commission)
const TECH_SHARE = 0.88;

const ago = (ms: number) => new Date(Date.now() - ms);
const ahead = (ms: number) => new Date(Date.now() + ms);
/** Day [days] from today at [hour]:00 local time. */
function at(days: number, hour: number) {
  const d = new Date();
  d.setDate(d.getDate() + days);
  d.setHours(hour, 0, 0, 0);
  return d;
}

/** Deletes every demo account and what it owns (bookings first, since they don't cascade). */
async function wipe() {
  const users = await prisma.user.findMany({ where: { email: { endsWith: DOMAIN } }, select: { id: true } });
  const userIds = users.map(u => u.id);
  if (userIds.length === 0) return;
  const techIds = (await prisma.technician.findMany({ where: { userId: { in: userIds } }, select: { id: true } })).map(t => t.id);
  const bookingWhere = { OR: [{ customerId: { in: userIds } }, { technicianId: { in: techIds } }] };
  const bookingIds = (await prisma.booking.findMany({ where: bookingWhere, select: { id: true } })).map(b => b.id);
  await prisma.$transaction([
    prisma.message.deleteMany({ where: { OR: [{ bookingId: { in: bookingIds } }, { senderId: { in: userIds } }] } }),
    prisma.bookingEvent.deleteMany({ where: { bookingId: { in: bookingIds } } }),
    prisma.jobPhoto.deleteMany({ where: { bookingId: { in: bookingIds } } }),
    prisma.extraCharge.deleteMany({ where: { bookingId: { in: bookingIds } } }),
    prisma.payment.deleteMany({ where: { bookingId: { in: bookingIds } } }),
    prisma.review.deleteMany({ where: { OR: [{ bookingId: { in: bookingIds } }, { customerId: { in: userIds } }, { technicianId: { in: techIds } }] } }),
    prisma.booking.deleteMany({ where: { id: { in: bookingIds } } }),
    prisma.repairRequest.deleteMany({ where: { customerId: { in: userIds } } }),
    prisma.customerSubscription.deleteMany({ where: { OR: [{ customerId: { in: userIds } }, { technicianId: { in: techIds } }] } }),
    prisma.technicianService.deleteMany({ where: { technicianId: { in: techIds } } }),
    prisma.technician.deleteMany({ where: { id: { in: techIds } } }),
    prisma.user.deleteMany({ where: { id: { in: userIds } } }),
  ]);
}

async function main() {
  console.log('Seeding demo data...');
  await wipe();
  const passwordHash = await bcrypt.hash(PASSWORD, 10);
  const categories = await prisma.serviceCategory.findMany();
  const cat = (name: string) => {
    const c = categories.find(x => x.name === name);
    if (!c) throw new Error(`Category ${name} is missing; run npm run prisma:seed first`);
    return c;
  };
  const ac = cat('AC'), washer = cat('Washing Machine'), fridge = cat('Refrigerator'), heater = cat('Water Heater');
  const settings = await PricingService.settings();

  // USERS ----------------------------------------------------------------------------
  let phone = 81300000100;
  const user = (name: string, local: string, role: 'CUSTOMER' | 'TECHNICIAN' | 'ADMIN', extra: Partial<Prisma.UserCreateInput> = {}) =>
    prisma.user.create({ data: { name, email: local + DOMAIN, phone: '0' + phone++, passwordHash, role, createdAt: ago(60 * DAY), ...extra } });

  const rina = await user('Rina Wijaya', 'rina', 'CUSTOMER', { createdAt: ago(36 * DAY) });
  const hendra = await user('Hendra Saputra', 'hendra', 'CUSTOMER');
  const sari = await user('Sari Putri', 'sari', 'CUSTOMER');
  const dewi = await user('Dewi Lestari', 'dewi', 'CUSTOMER');
  const maya = await user('Maya Anggraini', 'maya', 'CUSTOMER');
  await user('Tono Nugraha', 'tono', 'CUSTOMER', { suspendedAt: ago(DAY), suspendedIndefinitely: true, suspensionReason: 'Fake bookings' });
  await user('Admin Ops', 'admin', 'ADMIN');
  const customers = [hendra, sari, dewi, maya];

  // TECHNICIANS ----------------------------------------------------------------------
  const technician = async (name: string, local: string, data: Partial<Prisma.TechnicianCreateWithoutUserInput>, services: { id: string }[], joined = 200) => {
    const u = await user(name, local, 'TECHNICIAN', { createdAt: ago(joined * DAY) });
    const t = await prisma.technician.create({
      data: {
        userId: u.id, verificationStatus: 'APPROVED', isAvailable: true, createdAt: ago(joined * DAY),
        services: { create: services.map(s => ({ categoryId: s.id })) },
        ...data,
      },
    });
    return { user: u, tech: t };
  };
  const budi = await technician('Budi Santoso', 'budi', {
    bio: 'Experienced appliance repair technician with 8 years in Jakarta. AC and fridge specialist.',
    serviceAreas: ['Jakarta Selatan', 'Jakarta Pusat'], isCertified: true, latitude: -6.2276, longitude: 106.8085,
  }, [ac, fridge, washer, heater]);
  const andi = await technician('Andi Pratama', 'andi', {
    bio: 'AC and refrigerator specialist, quick and tidy.', serviceAreas: ['Jakarta Selatan'], latitude: -6.2441, longitude: 106.7998,
  }, [ac, fridge], 120);
  const joko = await technician('Joko Susilo', 'joko', {
    bio: 'New on ServiceScout, 3 years fixing water heaters and ACs.', serviceAreas: ['Jakarta Selatan', 'Jakarta Utara'], latitude: -6.2190, longitude: 106.8230,
  }, [ac, heater], 20);
  const fajar = await technician('Fajar Nugroho', 'fajar', {
    bio: 'AC and fridge technician, 5 years in East Jakarta.', serviceAreas: ['Jakarta Timur', 'Bekasi'], verificationStatus: 'PENDING', isAvailable: false,
  }, [ac, fridge], 2);
  await technician('Lina Marlina', 'lina', { serviceAreas: ['Depok'], verificationStatus: 'PENDING', isAvailable: false, latitude: -6.4025, longitude: 106.7942 }, [washer], 1);
  await technician('Hadi Wijaya', 'hadi', { serviceAreas: ['Tangerang'], verificationStatus: 'REJECTED', isAvailable: false }, [washer], 30);

  // Documents: Budi's all accepted, Fajar's waiting for review (AD3)
  for (const type of ['ID_CARD', 'CERTIFICATE', 'SELFIE', 'TOOLS', 'PORTFOLIO'] as const) {
    const photos = type === 'PORTFOLIO' ? [1, 2, 3].map(n => `/uploads/demo-portfolio-${n}.jpg`) : [];
    await prisma.technicianDocument.create({ data: { technicianId: budi.tech.id, type, url: photos[0] ?? `/uploads/demo-${type.toLowerCase()}.jpg`, photos, status: 'ACCEPTED', reviewedAt: ago(150 * DAY), createdAt: ago(160 * DAY) } });
    await prisma.technicianDocument.create({ data: { technicianId: fajar.tech.id, type, url: `/uploads/demo-${type.toLowerCase()}.jpg`, createdAt: ago(2 * DAY) } });
  }

  // HELPERS --------------------------------------------------------------------------
  type Tech = typeof budi;
  const location = { latitude: -6.2297, longitude: 106.8076, address: 'Jalan Senopati No. 42, Senayan, Jakarta Selatan', addressNote: 'Apartment 12B, ask security at the lobby' };
  const requestFor = (customerId: string, categoryId: string, description: string, status: Prisma.RepairRequestCreateInput['status'], createdAt: Date, loc: Partial<typeof location> = location) =>
    prisma.repairRequest.create({ data: { customerId, categoryId, description, status, createdAt, latitude: loc.latitude ?? -6.24, longitude: loc.longitude ?? 106.80, address: loc.address, addressNote: loc.addressNote } });
  const event = (type: string, actorRole: 'CUSTOMER' | 'TECHNICIAN', createdAt: Date) => ({ type, actorRole, createdAt });

  /** A finished, paid job with a review: builds the technician's real rating (reviews are the source of the cache). */
  let order = 1;
  async function pastJob(t: Tech, customer: { id: string }, category: { id: string; basePrice: number }, rating: number, comment: string | null, daysAgo: number) {
    const done = ago(daysAgo * DAY);
    const service = category.basePrice;
    const total = service;
    const req = await requestFor(customer.id, category.id, 'Regular check and repair', 'COMPLETED', new Date(done.getTime() - 2 * DAY), {});
    const booking = await prisma.booking.create({
      data: {
        repairRequestId: req.id, customerId: customer.id, technicianId: t.tech.id, scheduledAt: done, status: 'COMPLETED',
        servicePrice: service, totalPrice: total, paymentStatus: 'PAID', createdAt: req.createdAt,
        completionWork: ['Checked the unit', 'Cleaned filters and coils'],
        events: { create: [event('BOOKED', 'CUSTOMER', req.createdAt), event('ACCEPTED', 'TECHNICIAN', req.createdAt), event('STARTED', 'TECHNICIAN', done), event('COMPLETED', 'TECHNICIAN', new Date(done.getTime() + HOUR)), event('PAID', 'CUSTOMER', new Date(done.getTime() + 2 * HOUR))] },
        payment: { create: { orderId: `SS-demo-${order++}-${Date.now()}`, amount: total, method: 'QRIS', status: 'PAID', paidAt: new Date(done.getTime() + 2 * HOUR) } },
      },
    });
    await prisma.review.create({ data: { bookingId: booking.id, customerId: customer.id, technicianId: t.tech.id, rating, comment, createdAt: new Date(done.getTime() + 3 * HOUR) } });
  }
  const comments = ['Fixed my AC perfectly, highly recommended.', 'Arrived on time and explained everything.', 'Very professional and tidy.', 'Fast and friendly.', null, 'Good work, fair price.'];

  // Budi: 20 × 5★ + 5 × 4★ = 4.8 from 25 reviews → top rated
  for (let i = 0; i < 25; i++) {
    await pastJob(budi, customers[i % customers.length], [ac, fridge, washer, heater][i % 4], i < 20 ? 5 : 4, comments[i % comments.length], 7 + i * 6);
  }
  // Andi: 9 × 5★ + 1 × 4★ = 4.9 from 10 reviews (not top rated yet: needs 20)
  for (let i = 0; i < 10; i++) await pastJob(andi, customers[(i + 1) % customers.length], [ac, fridge][i % 2], i < 9 ? 5 : 4, comments[(i + 2) % comments.length], 5 + i * 9);
  // Joko: 2 jobs so far → counts as a new technician (−10%)
  await pastJob(joko, maya, heater, 5, 'Great first job, very careful.', 10);
  await pastJob(joko, sari, ac, 4, null, 4);

  for (const t of [budi, andi, joko]) {
    const stats = await prisma.review.aggregate({ where: { technicianId: t.tech.id }, _avg: { rating: true }, _count: { _all: true } });
    t.tech = await prisma.technician.update({ where: { id: t.tech.id }, data: { rating: stats._avg.rating ?? 0, totalReviews: stats._count._all } });
  }
  const jobs = await PricingService.completedJobs([budi.tech.id, andi.tech.id, joko.tech.id]);
  const priceOf = (t: Tech, category: { basePrice: number }) =>
    PricingService.priceFor(category.basePrice, { ...t.tech, completedJobs: jobs.get(t.tech.id) ?? 0 }, settings).finalPrice;

  // RINA'S STORY ---------------------------------------------------------------------
  // 1. AC with Budi, scheduled tomorrow 10:00, with a short chat
  {
    const service = priceOf(budi, ac);
    const req = await requestFor(rina.id, ac.id, 'My AC is not cooling properly, makes loud noise', 'ACCEPTED', ago(5 * HOUR));
    const b = await prisma.booking.create({
      data: {
        repairRequestId: req.id, customerId: rina.id, technicianId: budi.tech.id, scheduledAt: at(1, 10), status: 'SCHEDULED',
        servicePrice: service, totalPrice: service, createdAt: req.createdAt,
        events: { create: [event('BOOKED', 'CUSTOMER', ago(5 * HOUR)), event('ACCEPTED', 'TECHNICIAN', ago(4 * HOUR))] },
      },
    });
    for (const [from, text, h] of [[budi.user.id, 'Hi Rina, I’ll be there tomorrow at 10. Is parking available?', 3.5], [rina.id, 'Yes, use the visitor parking at the lobby. Thanks!', 3], [budi.user.id, 'Great, see you tomorrow.', 2.9]] as const) {
      await prisma.message.create({ data: { bookingId: b.id, senderId: from, content: text, createdAt: ago(h * HOUR) } });
    }
  }
  // 2. Washing machine with Budi, in progress, waiting on a required extra charge (C9 Extra charge request)
  {
    const service = priceOf(budi, washer);
    const req = await requestFor(rina.id, washer.id, 'Drum won’t spin and it smells burnt', 'ACCEPTED', ago(DAY));
    await prisma.booking.create({
      data: {
        repairRequestId: req.id, customerId: rina.id, technicianId: budi.tech.id, scheduledAt: ago(40 * 60 * 1000), status: 'IN_PROGRESS',
        servicePrice: service, totalPrice: service, createdAt: req.createdAt,
        events: { create: [event('BOOKED', 'CUSTOMER', ago(DAY)), event('ACCEPTED', 'TECHNICIAN', ago(23 * HOUR)), event('ON_THE_WAY', 'TECHNICIAN', ago(HOUR)), event('STARTED', 'TECHNICIAN', ago(40 * 60 * 1000)), event('EXTRA_REQUESTED', 'TECHNICIAN', ago(10 * 60 * 1000))] },
        extraCharges: { create: { item: 'Replace capacitor (35 µF)', amount: 85000, required: true, note: 'The old one is swollen, so the motor can’t start.', createdAt: ago(10 * 60 * 1000) } },
      },
    });
  }
  // 3. Fridge with Andi: he suggested another time (proposal 1 of 3)
  {
    const service = priceOf(andi, fridge);
    const req = await requestFor(rina.id, fridge.id, 'Fridge not cold since yesterday', 'MATCHED', ago(3 * HOUR));
    await prisma.booking.create({
      data: {
        repairRequestId: req.id, customerId: rina.id, technicianId: andi.tech.id, scheduledAt: at(1, 14), proposedAt: at(2, 14), proposedBy: andi.user.id, proposalCount: 1,
        status: 'RESCHEDULE_PROPOSED', servicePrice: service, totalPrice: service, createdAt: req.createdAt,
        events: { create: [event('BOOKED', 'CUSTOMER', ago(3 * HOUR)), event('TIME_PROPOSED', 'TECHNICIAN', ago(2 * HOUR))] },
      },
    });
  }
  // 4. Water heater with Budi: done yesterday, not paid yet (pay through Midtrans in the demo)
  {
    const service = priceOf(budi, heater);
    const req = await requestFor(rina.id, heater.id, 'No hot water in the shower', 'COMPLETED', ago(3 * DAY));
    await prisma.booking.create({
      data: {
        repairRequestId: req.id, customerId: rina.id, technicianId: budi.tech.id, scheduledAt: at(-1, 9), status: 'COMPLETED',
        servicePrice: service, totalPrice: service, createdAt: req.createdAt,
        completionWork: ['Replaced the heating element', 'Checked the thermostat and valve'],
        completionNote: 'The element was burnt out. Water heats normally now; descale it once a year.',
        events: { create: [event('BOOKED', 'CUSTOMER', ago(3 * DAY)), event('ACCEPTED', 'TECHNICIAN', ago(3 * DAY - HOUR)), event('ON_THE_WAY', 'TECHNICIAN', at(-1, 8)), event('STARTED', 'TECHNICIAN', at(-1, 9)), event('COMPLETED', 'TECHNICIAN', at(-1, 10))] },
      },
    });
  }
  // 5. AC with Joko two weeks ago: paid and reviewed
  {
    const service = priceOf(joko, ac);
    const total = service;
    const req = await requestFor(rina.id, ac.id, 'AC dripping water inside the room', 'COMPLETED', ago(15 * DAY));
    const b = await prisma.booking.create({
      data: {
        repairRequestId: req.id, customerId: rina.id, technicianId: joko.tech.id, scheduledAt: ago(14 * DAY), status: 'COMPLETED',
        servicePrice: service, totalPrice: total, paymentStatus: 'PAID', createdAt: req.createdAt,
        completionWork: ['Cleared the drain pipe', 'Cleaned the indoor unit'],
        events: { create: [event('BOOKED', 'CUSTOMER', ago(15 * DAY)), event('ACCEPTED', 'TECHNICIAN', ago(15 * DAY)), event('STARTED', 'TECHNICIAN', ago(14 * DAY)), event('COMPLETED', 'TECHNICIAN', ago(14 * DAY - HOUR)), event('PAID', 'CUSTOMER', ago(14 * DAY - 2 * HOUR))] },
        payment: { create: { orderId: `SS-demo-rina-${Date.now()}`, amount: total, method: 'QRIS', status: 'PAID', paidAt: ago(14 * DAY - 2 * HOUR) } },
      },
    });
    await prisma.review.create({ data: { bookingId: b.id, customerId: rina.id, technicianId: joko.tech.id, rating: 5, comment: 'Quick and clean, the AC is quiet again.', createdAt: ago(14 * DAY - 3 * HOUR) } });
  }
  // Rina saved Budi
  await prisma.favoriteTechnician.create({ data: { customerId: rina.id, technicianId: budi.tech.id, createdAt: ago(20 * DAY) } });
  // Saved addresses (C11): Home is the default, so the map picker starts there
  await prisma.savedAddress.createMany({ data: [
    { userId: rina.id, label: 'Home', address: location.address, note: location.addressNote, latitude: location.latitude, longitude: location.longitude, isDefault: true, createdAt: ago(30 * DAY) },
    { userId: rina.id, label: 'Office', address: 'Jalan Jenderal Sudirman Kav. 52, Senayan, Jakarta Selatan', note: 'Tower A, 15th floor', latitude: -6.2253, longitude: 106.8086, createdAt: ago(29 * DAY) },
  ] });

  // Renewal history for AD10: Maya renewed her Home plan, Dewi's ended without a renewal. Dewi can renew from My plan.
  {
    const home = await prisma.subscriptionPlan.findUnique({ where: { name: 'Home' } });
    if (home) {
      const payout = Math.round(home.price / home.visits * TECH_SHARE / 1000) * 1000;
      const units = [{ name: 'Bedroom AC', categoryId: ac.id }];
      const started = ago(380 * DAY);
      await prisma.customerSubscription.create({
        data: {
          customerId: maya.id, planId: home.id, technicianId: andi.tech.id, status: 'ACTIVE', price: home.price, visitsTotal: home.visits * 2,
          units, address: 'Jalan Kemang Raya No. 8, Jakarta Selatan', firstVisitAt: ago(375 * DAY),
          orderId: `PL-demo-maya-${Date.now()}`, method: 'QRIS', paidAt: started, startsAt: started, endsAt: ahead(350 * DAY), createdAt: started,
          visits: { create: Array.from({ length: home.visits * 2 }, (_, i) => {
            const at = new Date(ago(375 * DAY).getTime() + i * 91 * DAY);
            return { number: i + 1, payout, scheduledAt: at, ...(at < new Date() ? { status: 'COMPLETED' as const, startedAt: at, completedAt: new Date(at.getTime() + HOUR) } : {}) };
          }) },
          renewals: { create: { price: home.price, visits: home.visits, status: 'PAID', orderId: `PL-R-demo-maya-${Date.now()}`, method: 'QRIS', paidAt: ago(16 * DAY), createdAt: ago(16 * DAY) } },
        },
      });
      const hendraStart = ago(430 * DAY);
      await prisma.customerSubscription.create({
        data: {
          customerId: hendra.id, planId: home.id, technicianId: andi.tech.id, status: 'EXPIRED', price: home.price, visitsTotal: home.visits,
          units, address: 'Jalan Tebet Raya No. 5, Jakarta Selatan', firstVisitAt: ago(425 * DAY),
          orderId: `PL-demo-hendra-${Date.now()}`, method: 'QRIS', paidAt: hendraStart, startsAt: hendraStart, endsAt: ago(65 * DAY), createdAt: hendraStart,
          visits: { create: Array.from({ length: home.visits }, (_, i) => {
            const at = new Date(ago(425 * DAY).getTime() + i * 91 * DAY);
            return { number: i + 1, payout, scheduledAt: at, status: 'COMPLETED' as const, startedAt: at, completedAt: new Date(at.getTime() + HOUR) };
          }) },
        },
      });
      const dewiStart = ago(385 * DAY);
      await prisma.customerSubscription.create({
        data: {
          customerId: dewi.id, planId: home.id, technicianId: andi.tech.id, status: 'EXPIRED', price: home.price, visitsTotal: home.visits,
          units, address: 'Jalan Cikini Raya No. 21, Jakarta Pusat', firstVisitAt: ago(380 * DAY),
          orderId: `PL-demo-dewi-${Date.now()}`, method: 'EWALLET', paidAt: dewiStart, startsAt: dewiStart, endsAt: ago(20 * DAY), createdAt: dewiStart,
          visits: { create: Array.from({ length: home.visits }, (_, i) => {
            const at = new Date(ago(380 * DAY).getTime() + i * 91 * DAY);
            return { number: i + 1, payout, scheduledAt: at, status: 'COMPLETED' as const, startedAt: at, completedAt: new Date(at.getTime() + HOUR) };
          }) },
        },
      });
    }
  }

  // Family plan with Budi: paid two weeks ago, first visit done
  {
    const plan = await prisma.subscriptionPlan.findUnique({ where: { name: 'Family' } });
    if (plan) {
      const paidAt = ago(14 * DAY);
      const endsAt = new Date(paidAt); endsAt.setFullYear(endsAt.getFullYear() + 1);
      const payout = Math.round(plan.price / plan.visits * TECH_SHARE / 1000) * 1000;
      const first = ago(10 * DAY);
      await prisma.customerSubscription.create({
        data: {
          customerId: rina.id, planId: plan.id, technicianId: budi.tech.id, status: 'ACTIVE', price: plan.price, visitsTotal: plan.visits,
          units: [{ name: 'Living room AC', categoryId: ac.id }, { name: 'Bedroom AC', categoryId: ac.id }, { name: 'Water heater', categoryId: heater.id }],
          address: location.address, latitude: location.latitude, longitude: location.longitude, firstVisitAt: first,
          orderId: `PL-demo-${Date.now()}`, method: 'QRIS', paidAt, startsAt: paidAt, endsAt, createdAt: paidAt,
          visits: {
            create: Array.from({ length: plan.visits }, (_, i) => ({
              number: i + 1, payout, scheduledAt: new Date(first.getTime() + i * 91 * DAY),
              ...(i === 0 ? { status: 'COMPLETED' as const, startedAt: first, completedAt: new Date(first.getTime() + 2 * HOUR), note: 'Bedroom AC drain was slow, check again.' } : {}),
            })),
          },
        },
      });
    }
  }

  // BUDI'S QUEUE ---------------------------------------------------------------------
  // A new request waiting for him (T1), and another job later today
  {
    const service = priceOf(budi, washer);
    const req = await requestFor(hendra.id, washer.id, 'Washer leaking water from the bottom', 'MATCHED', ago(30 * 60 * 1000), { latitude: -6.2350, longitude: 106.8150, address: 'Jalan Gunawarman No. 8, Kebayoran Baru' });
    await prisma.booking.create({
      data: {
        repairRequestId: req.id, customerId: hendra.id, technicianId: budi.tech.id, scheduledAt: at(1, 9), status: 'PENDING_ACCEPTANCE',
        servicePrice: service, totalPrice: service, createdAt: req.createdAt,
        events: { create: [event('BOOKED', 'CUSTOMER', ago(30 * 60 * 1000))] },
      },
    });
  }
  {
    const service = priceOf(budi, fridge);
    const req = await requestFor(sari.id, fridge.id, 'Freezer frosting up', 'ACCEPTED', ago(DAY), { latitude: -6.2420, longitude: 106.7990, address: 'Jalan Wijaya I No. 15, Kebayoran Baru' });
    await prisma.booking.create({
      data: {
        repairRequestId: req.id, customerId: sari.id, technicianId: budi.tech.id, scheduledAt: at(0, 16), status: 'SCHEDULED',
        servicePrice: service, totalPrice: service, createdAt: req.createdAt,
        events: { create: [event('BOOKED', 'CUSTOMER', ago(DAY)), event('ACCEPTED', 'TECHNICIAN', ago(DAY - HOUR))] },
      },
    });
  }

  // Andi has a week-long boost running (Promoted badge)
  await prisma.promotion.create({
    data: { technicianId: andi.tech.id, plan: 'WEEK', days: 7, price: 25000, status: 'PAID', orderId: `PR-demo-${Date.now()}`, method: 'EWALLET', startsAt: ago(2 * DAY), endsAt: ahead(5 * DAY), createdAt: ago(2 * DAY) },
  });
  // Budi bought the Verified badge (T9 shows it as Active)
  await prisma.promotion.create({
    data: { technicianId: budi.tech.id, plan: 'BADGE', days: 365, price: 49000, status: 'PAID', orderId: `PR-demo-badge-${Date.now()}`, method: 'QRIS', startsAt: ago(45 * DAY), endsAt: ahead(320 * DAY), createdAt: ago(45 * DAY) },
  });

  console.log('Demo data ready. Log in with password', PASSWORD + ':');
  for (const who of ['rina (customer)', 'budi (technician)', 'andi (technician)', 'admin (admin)']) console.log('  ' + who.split(' ')[0] + DOMAIN, who.split(' ')[1]);
  console.log('Prices now: Budi AC', priceOf(budi, ac), '· Andi AC', priceOf(andi, ac), '· Joko AC', priceOf(joko, ac));
}

main().catch(e => { console.error(e); process.exit(1); }).finally(async () => { await prisma.$disconnect(); });
