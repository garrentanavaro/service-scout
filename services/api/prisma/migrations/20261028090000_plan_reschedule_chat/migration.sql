-- Reschedule a plan visit (My plan): the customer's requested time waits for the technician
ALTER TABLE "PlanVisit" ADD COLUMN IF NOT EXISTS "proposedAt" TIMESTAMP(3);

-- Plan chat (My plan, T10): a message belongs to a booking or to a plan
ALTER TABLE "Message" ALTER COLUMN "bookingId" DROP NOT NULL;
ALTER TABLE "Message" ADD COLUMN IF NOT EXISTS "subscriptionId" TEXT;
CREATE INDEX IF NOT EXISTS "Message_subscriptionId_createdAt_idx" ON "Message"("subscriptionId", "createdAt");
ALTER TABLE "Message" ADD CONSTRAINT "Message_subscriptionId_fkey"
    FOREIGN KEY ("subscriptionId") REFERENCES "CustomerSubscription"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "Message" ADD CONSTRAINT "Message_one_thread"
    CHECK (("bookingId" IS NOT NULL) <> ("subscriptionId" IS NOT NULL));

-- Plan visit history, for notifications
CREATE TABLE IF NOT EXISTS "PlanVisitEvent" (
    "id" TEXT NOT NULL,
    "visitId" TEXT NOT NULL,
    "type" TEXT NOT NULL,
    "actorRole" "Role" NOT NULL,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "PlanVisitEvent_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS "PlanVisitEvent_visitId_idx" ON "PlanVisitEvent"("visitId");
ALTER TABLE "PlanVisitEvent" ADD CONSTRAINT "PlanVisitEvent_visitId_fkey"
    FOREIGN KEY ("visitId") REFERENCES "PlanVisit"("id") ON DELETE CASCADE ON UPDATE CASCADE;
