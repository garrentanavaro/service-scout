import { PrismaClient, Role, VerificationStatus } from '@prisma/client';
import * as bcrypt from 'bcrypt';

const prisma = new PrismaClient();

async function main() {
  console.log('Seeding Phase 2...');
  
  const passwordHash = await bcrypt.hash('password123', 10);

  // 1. Users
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

  const admin = await prisma.user.upsert({
    where: { email: 'admin@servicescout.com' },
    update: { passwordHash, name: 'Test Admin', role: Role.ADMIN },
    create: { email: 'admin@servicescout.com', phone: '081234567890', passwordHash, name: 'Test Admin', role: Role.ADMIN },
  });

  // 2. Categories
  const categoriesData = [
    { name: 'AC', basePrice: 150000 },
    { name: 'Washing Machine', basePrice: 120000 },
    { name: 'Refrigerator', basePrice: 130000 },
    { name: 'Water Heater', basePrice: 100000 },
  ];

  const categories = [];
  for (const cat of categoriesData) {
    const created = await prisma.serviceCategory.upsert({
      where: { name: cat.name },
      update: { basePrice: cat.basePrice },
      create: { name: cat.name, basePrice: cat.basePrice, description: `Repair for ${cat.name}` },
    });
    categories.push(created);
  }

  // 3. Technician Profile
  const techProfile = await prisma.technician.upsert({
    where: { userId: technician.id },
    update: {
      bio: "Experienced appliance repair technician",
      verificationStatus: VerificationStatus.APPROVED,
      serviceAreas: ["Jakarta Selatan", "Jakarta Pusat"],
      basePrice: 150000,
      rating: 4.8,
      totalReviews: 25,
      isAvailable: true,
    },
    create: {
      userId: technician.id,
      bio: "Experienced appliance repair technician",
      verificationStatus: VerificationStatus.APPROVED,
      serviceAreas: ["Jakarta Selatan", "Jakarta Pusat"],
      basePrice: 150000,
      rating: 4.8,
      totalReviews: 25,
      isAvailable: true,
    },
  });

  // 4. Link Technician to Categories
  for (const cat of categories) {
    await prisma.technicianService.upsert({
      where: {
        technicianId_categoryId: {
          technicianId: techProfile.id,
          categoryId: cat.id
        }
      },
      update: {},
      create: {
        technicianId: techProfile.id,
        categoryId: cat.id,
      },
    });
  }

  console.log('Seed completed.');
  console.log('Users:', await prisma.user.count());
  console.log('Categories:', await prisma.serviceCategory.count());
  console.log('Technicians:', await prisma.technician.count());
  console.log('TechnicianServices:', await prisma.technicianService.count());
}

main()
  .catch(e => {
    console.error(e);
    process.exit(1);
  })
  .finally(async () => {
    await prisma.$disconnect();
  });
