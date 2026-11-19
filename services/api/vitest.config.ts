import { defineConfig } from 'vitest/config';

/**
 * Integration tests run the real Express app against their own database (servicescout_test in the
 * same Docker container), so the demo data in `servicescout` is never touched. CI points
 * TEST_DATABASE_URL at its own Postgres.
 */
const testDatabaseUrl = process.env.TEST_DATABASE_URL
  ?? 'postgresql://postgres:postgres@localhost:5432/servicescout_test?schema=public';

export default defineConfig({
  test: {
    env: {
      DATABASE_URL: testDatabaseUrl,
      JWT_SECRET: 'test-jwt-secret',
      // Dummy key: Midtrans is mocked, the key only signs test notifications
      MIDTRANS_SERVER_KEY: 'test-server-key',
      MIDTRANS_IS_PRODUCTION: 'false',
      // Never the real Firebase key: push tests use their own sender
      FIREBASE_SERVICE_ACCOUNT: '',
    },
    globalSetup: './test/globalSetup.ts',
    setupFiles: ['./test/setup.ts'],
    // One database for all files, so files run one after another
    fileParallelism: false,
    testTimeout: 20_000,
    hookTimeout: 60_000,
  },
});
