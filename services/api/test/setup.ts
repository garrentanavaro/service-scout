import { afterAll, beforeAll, vi } from 'vitest';
import { PrismaClient } from '@prisma/client';

// Its own client: importing helpers here would load the app before a test file's vi.mock() (e.g. Midtrans) applies
const prisma = new PrismaClient();

// Each file starts from empty tables (the migrations table stays)
beforeAll(async () => {
  const tables = await prisma.$queryRaw<{ tablename: string }[]>`
    SELECT tablename FROM pg_tables WHERE schemaname = 'public' AND tablename <> '_prisma_migrations'`;
  if (tables.length > 0) {
    await prisma.$executeRawUnsafe(`TRUNCATE ${tables.map(t => `"${t.tablename}"`).join(', ')} RESTART IDENTITY CASCADE`);
  }
  // The error handler logs every rejected request; the assertions already cover them
  vi.spyOn(console, 'error').mockImplementation(() => {});
  vi.spyOn(console, 'log').mockImplementation(() => {});
});

afterAll(async () => {
  await prisma.$disconnect();
});
