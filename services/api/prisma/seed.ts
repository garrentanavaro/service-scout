import { PrismaClient, Role } from '@prisma/client';
const prisma = new PrismaClient();
async function main() {
  console.log('Seeding...');
  const admin = await prisma.user.upsert({
    where: { email: 'admin@servicescout.com' },
    update: {},
    create: {
      email: 'admin@servicescout.com',
      phone: '1234567890',
      passwordHash: 'dummy_hash',
      name: 'Admin',
      role: Role.ADMIN,
    },
  });
  console.log({ admin });
}
main().catch(e => { console.error(e); process.exit(1); }).finally(async () => { await prisma.$disconnect(); });
