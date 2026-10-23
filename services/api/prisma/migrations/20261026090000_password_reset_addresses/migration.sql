-- A request whose job finished (completed, or closed as a check visit)
ALTER TYPE "RequestStatus" ADD VALUE IF NOT EXISTS 'COMPLETED';

-- Address picked on the map (C2), plus details for the technician (gate, floor, unit)
ALTER TABLE "RepairRequest" ADD COLUMN IF NOT EXISTS "address" TEXT;
ALTER TABLE "RepairRequest" ADD COLUMN IF NOT EXISTS "addressNote" TEXT;

-- One-time 6-digit codes for "Forgot password" (A5); only a bcrypt hash is stored
CREATE TABLE IF NOT EXISTS "PasswordReset" (
    "id" TEXT NOT NULL,
    "userId" TEXT NOT NULL,
    "codeHash" TEXT NOT NULL,
    "attempts" INTEGER NOT NULL DEFAULT 0,
    "expiresAt" TIMESTAMP(3) NOT NULL,
    "verifiedAt" TIMESTAMP(3),
    "usedAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "PasswordReset_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS "PasswordReset_userId_idx" ON "PasswordReset"("userId");
ALTER TABLE "PasswordReset" ADD CONSTRAINT "PasswordReset_userId_fkey"
    FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
