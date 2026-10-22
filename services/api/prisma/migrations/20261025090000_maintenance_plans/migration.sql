DO $$ BEGIN
    CREATE TYPE "PlanPeriod" AS ENUM ('YEAR', 'MONTH');
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;
DO $$ BEGIN
    CREATE TYPE "SubscriptionStatus" AS ENUM ('PENDING_PAYMENT', 'ACTIVE', 'EXPIRED', 'CANCELLED');
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;
DO $$ BEGIN
    CREATE TYPE "PlanVisitStatus" AS ENUM ('SCHEDULED', 'IN_PROGRESS', 'COMPLETED');
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

-- Maintenance plans, paid upfront (admin, AD10)
CREATE TABLE IF NOT EXISTS "SubscriptionPlan" (
    "id" TEXT NOT NULL,
    "name" TEXT NOT NULL,
    "description" TEXT,
    "price" DOUBLE PRECISION NOT NULL,
    "period" "PlanPeriod" NOT NULL DEFAULT 'YEAR',
    "visits" INTEGER NOT NULL,
    "maxUnits" INTEGER NOT NULL,
    "categoryIds" TEXT[],
    "active" BOOLEAN NOT NULL DEFAULT true,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "SubscriptionPlan_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS "SubscriptionPlan_name_key" ON "SubscriptionPlan"("name");

-- A customer's plan: paid through Midtrans (PL- orders), served by one top-rated technician
CREATE TABLE IF NOT EXISTS "CustomerSubscription" (
    "id" TEXT NOT NULL,
    "customerId" TEXT NOT NULL,
    "planId" TEXT NOT NULL,
    "technicianId" TEXT,
    "status" "SubscriptionStatus" NOT NULL DEFAULT 'PENDING_PAYMENT',
    "price" DOUBLE PRECISION NOT NULL,
    "visitsTotal" INTEGER NOT NULL,
    "units" JSONB NOT NULL,
    "address" TEXT NOT NULL,
    "latitude" DOUBLE PRECISION,
    "longitude" DOUBLE PRECISION,
    "firstVisitAt" TIMESTAMP(3) NOT NULL,
    "orderId" TEXT NOT NULL,
    "redirectUrl" TEXT,
    "method" TEXT,
    "paidAt" TIMESTAMP(3),
    "startsAt" TIMESTAMP(3),
    "endsAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "CustomerSubscription_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS "CustomerSubscription_orderId_key" ON "CustomerSubscription"("orderId");
CREATE INDEX IF NOT EXISTS "CustomerSubscription_customerId_idx" ON "CustomerSubscription"("customerId");
CREATE INDEX IF NOT EXISTS "CustomerSubscription_technicianId_idx" ON "CustomerSubscription"("technicianId");
ALTER TABLE "CustomerSubscription" ADD CONSTRAINT "CustomerSubscription_customerId_fkey"
    FOREIGN KEY ("customerId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "CustomerSubscription" ADD CONSTRAINT "CustomerSubscription_planId_fkey"
    FOREIGN KEY ("planId") REFERENCES "SubscriptionPlan"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE "CustomerSubscription" ADD CONSTRAINT "CustomerSubscription_technicianId_fkey"
    FOREIGN KEY ("technicianId") REFERENCES "Technician"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- The visits a plan includes; the technician is paid per finished visit
CREATE TABLE IF NOT EXISTS "PlanVisit" (
    "id" TEXT NOT NULL,
    "subscriptionId" TEXT NOT NULL,
    "number" INTEGER NOT NULL,
    "scheduledAt" TIMESTAMP(3) NOT NULL,
    "status" "PlanVisitStatus" NOT NULL DEFAULT 'SCHEDULED',
    "payout" DOUBLE PRECISION NOT NULL,
    "note" TEXT,
    "startedAt" TIMESTAMP(3),
    "completedAt" TIMESTAMP(3),
    CONSTRAINT "PlanVisit_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS "PlanVisit_subscriptionId_number_key" ON "PlanVisit"("subscriptionId", "number");
ALTER TABLE "PlanVisit" ADD CONSTRAINT "PlanVisit_subscriptionId_fkey"
    FOREIGN KEY ("subscriptionId") REFERENCES "CustomerSubscription"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- Example plans from the Figma frames (prices are examples until the team decides)
INSERT INTO "SubscriptionPlan" ("id", "name", "description", "price", "period", "visits", "maxUnits", "categoryIds")
SELECT 'plan-home', 'Home', 'AC cleaning four times a year', 540000, 'YEAR', 4, 1,
       ARRAY(SELECT "id" FROM "ServiceCategory" WHERE "name" = 'AC')
WHERE NOT EXISTS (SELECT 1 FROM "SubscriptionPlan" WHERE "name" = 'Home');
INSERT INTO "SubscriptionPlan" ("id", "name", "description", "price", "period", "visits", "maxUnits", "categoryIds")
SELECT 'plan-family', 'Family', 'ACs and the water heater, four times a year', 1290000, 'YEAR', 4, 3,
       ARRAY(SELECT "id" FROM "ServiceCategory" WHERE "name" IN ('AC', 'Water Heater'))
WHERE NOT EXISTS (SELECT 1 FROM "SubscriptionPlan" WHERE "name" = 'Family');
INSERT INTO "SubscriptionPlan" ("id", "name", "description", "price", "period", "visits", "maxUnits", "categoryIds")
SELECT 'plan-business', 'Business', 'A visit every month for shops and offices', 450000, 'MONTH', 1, 10,
       ARRAY(SELECT "id" FROM "ServiceCategory")
WHERE NOT EXISTS (SELECT 1 FROM "SubscriptionPlan" WHERE "name" = 'Business');
