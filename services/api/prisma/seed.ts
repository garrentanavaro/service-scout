import { PrismaClient, Role, ServiceCategory, VerificationStatus } from '@prisma/client';
import * as bcrypt from 'bcrypt';

const prisma = new PrismaClient();

async function main() {
  console.log('Seeding Phase 3...');
  const passwordHash = await bcrypt.hash('password123', 10);

  // Users
  const customer = await prisma.user.upsert({
    where: { email: 'customer@servicescout.com' },
    update: { passwordHash, name: 'Test Customer', role: Role.CUSTOMER },
    create: { email: 'customer@servicescout.com', phone: '081234567891', passwordHash, name: 'Test Customer', role: Role.CUSTOMER },
  });
  const technician = await prisma.user.upsert({
    where: { email: 'technician@servicescout.com' },
    update: { passwordHash, name: 'Test Technician', role: Role.TECHNICIAN },
    create: { email: 'technician@servicescout.com', phone: '081234567892', passwordHash, name: 'Test Technician', role: Role.TECHNICIAN },
  });
  await prisma.user.upsert({
    where: { email: 'admin@servicescout.com' },
    update: { passwordHash, name: 'Test Admin', role: Role.ADMIN },
    create: { email: 'admin@servicescout.com', phone: '081234567890', passwordHash, name: 'Test Admin', role: Role.ADMIN },
  });

  // Categories
  const categoriesData = [
    { name: 'AC', basePrice: 150000, description: 'Air conditioner installation and repair' },
    { name: 'Washing Machine', basePrice: 120000, description: 'Washing machine repair and maintenance' },
    { name: 'Refrigerator', basePrice: 130000, description: 'Refrigerator and freezer repair' },
    { name: 'Water Heater', basePrice: 100000, description: 'Water heater installation and repair' },
  ];
  const categories: ServiceCategory[] = [];
  for (const cat of categoriesData) {
    const created = await prisma.serviceCategory.upsert({
      where: { name: cat.name },
      update: { basePrice: cat.basePrice, description: cat.description },
      create: cat,
    });
    categories.push(created);
  }

  // On a fresh database the plans migration runs before these categories exist, so its example plans
  // cover nothing yet. Give each one its services (only plans that still have none are touched).
  const categoryId = (name: string) => categories.find(c => c.name === name)!.id;
  const planServices: Record<string, string[]> = {
    Home: ['AC'],
    Family: ['AC', 'Water Heater'],
    Business: ['AC', 'Washing Machine', 'Refrigerator', 'Water Heater'],
  };
  for (const [name, services] of Object.entries(planServices)) {
    await prisma.subscriptionPlan.updateMany({ where: { name, categoryIds: { isEmpty: true } }, data: { categoryIds: services.map(categoryId) } });
  }

  // Technician Profile with Jakarta coordinates (-6.2615, 106.8106 = Menteng area)
  const techProfile = await prisma.technician.upsert({
    where: { userId: technician.id },
    update: {
      bio: 'Experienced appliance repair technician with 8 years in Jakarta',
      verificationStatus: VerificationStatus.APPROVED,
      serviceAreas: ['Jakarta Selatan', 'Jakarta Pusat'],
      basePrice: 150000,
      rating: 4.8,
      totalReviews: 25,
      isAvailable: true,
      latitude: -6.2615,
      longitude: 106.8106,
    },
    create: {
      userId: technician.id,
      bio: 'Experienced appliance repair technician with 8 years in Jakarta',
      verificationStatus: VerificationStatus.APPROVED,
      serviceAreas: ['Jakarta Selatan', 'Jakarta Pusat'],
      basePrice: 150000,
      rating: 4.8,
      totalReviews: 25,
      isAvailable: true,
      latitude: -6.2615,
      longitude: 106.8106,
    },
  });

  // Link technician to all categories
  for (const cat of categories) {
    await prisma.technicianService.upsert({
      where: { technicianId_categoryId: { technicianId: techProfile.id, categoryId: cat.id } },
      update: {},
      create: { technicianId: techProfile.id, categoryId: cat.id },
    });
  }

  // Sample repair request for demo
  const sampleRequest = await prisma.repairRequest.upsert({
    where: { id: 'seed-request-001' },
    update: {},
    create: {
      id: 'seed-request-001',
      customerId: customer.id,
      categoryId: categories[0].id,
      description: 'My AC is not cooling properly, makes loud noise',
      latitude: -6.2200,
      longitude: 106.8080,
      status: 'PENDING',
    },
  });

  // Sample booking for history screen
  const sampleBooking = await prisma.booking.upsert({
    where: { id: 'seed-booking-001' },
    update: {},
    create: {
      id: 'seed-booking-001',
      repairRequestId: sampleRequest.id,
      customerId: customer.id,
      technicianId: techProfile.id,
      scheduledAt: new Date(Date.now() + 24 * 60 * 60 * 1000),
      status: 'SCHEDULED',
      totalPrice: 157500,
      paymentStatus: 'PENDING',
    },
  });

  // Sample reviews for the test technician
  const reviewsData = [
    { rating: 5, comment: 'Excellent service! Very professional and fast.' },
    { rating: 5, comment: 'Fixed my AC perfectly, highly recommended.' },
    { rating: 4, comment: 'Good work, arrived on time.' },
  ];

  // We need customer users for reviews
  for (let i = 0; i < reviewsData.length; i++) {
    const rev = reviewsData[i];
    // For seed reviews we reuse the same customer (demo only)
    const existingReview = await prisma.review.findFirst({
      where: { technicianId: techProfile.id, comment: rev.comment }
    });
    if (!existingReview) {
      // Create a separate booking for each review to satisfy bookingId uniqueness
      const dummyRequest = await prisma.repairRequest.create({
        data: {
          customerId: customer.id,
          categoryId: categories[0].id,
          description: 'Past repair request for review seed',
          latitude: -6.2200,
          longitude: 106.8080,
          status: 'MATCHED',
        }
      });
      const dummyBooking = await prisma.booking.create({
        data: {
          repairRequestId: dummyRequest.id,
          customerId: customer.id,
          technicianId: techProfile.id,
          scheduledAt: new Date(Date.now() - (i + 1) * 7 * 24 * 60 * 60 * 1000),
          status: 'COMPLETED',
          totalPrice: 157500,
          paymentStatus: 'PAID',
        }
      });
      await prisma.review.create({
        data: {
          bookingId: dummyBooking.id,
          customerId: customer.id,
          technicianId: techProfile.id,
          rating: rev.rating,
          comment: rev.comment,
        }
      });
    }
  }

  // Keep the technician's rating in sync with the reviews that actually exist
  const stats = await prisma.review.aggregate({
    where: { technicianId: techProfile.id },
    _avg: { rating: true },
    _count: { _all: true },
  });
  await prisma.technician.update({
    where: { id: techProfile.id },
    data: { rating: stats._avg.rating ?? 0, totalReviews: stats._count._all },
  });

  console.log('Seed completed.');
  console.log('Users:', await prisma.user.count());
  console.log('Categories:', await prisma.serviceCategory.count());
  console.log('Technicians:', await prisma.technician.count());
  console.log('TechnicianServices:', await prisma.technicianService.count());
  console.log('RepairRequests:', await prisma.repairRequest.count());
  console.log('Bookings:', await prisma.booking.count());
  console.log('Reviews:', await prisma.review.count());
}

main().catch(e => { console.error(e); process.exit(1); }).finally(async () => { await prisma.$disconnect(); });
