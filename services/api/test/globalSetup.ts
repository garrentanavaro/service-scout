import { execSync } from 'child_process';
import { PrismaClient } from '@prisma/client';

/** Once per run: create the test database if needed and bring it to the latest migration. */
export default async function setup() {
  const url = process.env.TEST_DATABASE_URL
    ?? 'postgresql://postgres:postgres@localhost:5432/servicescout_test?schema=public';
  const name = new URL(url).pathname.slice(1);
  // Every test file empties all tables, so never run against a database that isn't clearly for tests
  if (!name.endsWith('_test')) throw new Error(`Refusing to run tests on "${name}": the database name must end with _test`);

  const admin = new PrismaClient({ datasources: { db: { url: url.replace(`/${name}`, '/postgres') } } });
  try {
    const exists = await admin.$queryRaw<unknown[]>`SELECT 1 FROM pg_database WHERE datname = ${name}`;
    if (exists.length === 0) await admin.$executeRawUnsafe(`CREATE DATABASE "${name}"`);
  } finally {
    await admin.$disconnect();
  }

  execSync('npx prisma migrate deploy', { env: { ...process.env, DATABASE_URL: url }, stdio: 'pipe' });
}
