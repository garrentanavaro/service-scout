-- The phones a user is logged in on (Firebase Cloud Messaging tokens)
CREATE TABLE IF NOT EXISTS "DeviceToken" (
    "id" TEXT NOT NULL,
    "userId" TEXT NOT NULL,
    "token" TEXT NOT NULL,
    "platform" TEXT NOT NULL DEFAULT 'android',
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "DeviceToken_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS "DeviceToken_token_key" ON "DeviceToken"("token");
CREATE INDEX IF NOT EXISTS "DeviceToken_userId_idx" ON "DeviceToken"("userId");
ALTER TABLE "DeviceToken" ADD CONSTRAINT "DeviceToken_userId_fkey"
    FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- C4 "Notify me when one is free"
CREATE TABLE IF NOT EXISTS "RequestWatch" (
    "id" TEXT NOT NULL,
    "requestId" TEXT NOT NULL,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "RequestWatch_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS "RequestWatch_requestId_key" ON "RequestWatch"("requestId");
ALTER TABLE "RequestWatch" ADD CONSTRAINT "RequestWatch_requestId_fkey"
    FOREIGN KEY ("requestId") REFERENCES "RepairRequest"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- Push outbox: a row with no pushedAt still has to go out. Everything so far is history.
ALTER TABLE "BookingEvent" ADD COLUMN IF NOT EXISTS "pushedAt" TIMESTAMP(3);
ALTER TABLE "PlanVisitEvent" ADD COLUMN IF NOT EXISTS "pushedAt" TIMESTAMP(3);
ALTER TABLE "Message" ADD COLUMN IF NOT EXISTS "pushedAt" TIMESTAMP(3);
UPDATE "BookingEvent" SET "pushedAt" = CURRENT_TIMESTAMP WHERE "pushedAt" IS NULL;
UPDATE "PlanVisitEvent" SET "pushedAt" = CURRENT_TIMESTAMP WHERE "pushedAt" IS NULL;
UPDATE "Message" SET "pushedAt" = CURRENT_TIMESTAMP WHERE "pushedAt" IS NULL;
CREATE INDEX IF NOT EXISTS "BookingEvent_pushedAt_idx" ON "BookingEvent"("pushedAt");
CREATE INDEX IF NOT EXISTS "PlanVisitEvent_pushedAt_idx" ON "PlanVisitEvent"("pushedAt");
CREATE INDEX IF NOT EXISTS "Message_pushedAt_idx" ON "Message"("pushedAt");
