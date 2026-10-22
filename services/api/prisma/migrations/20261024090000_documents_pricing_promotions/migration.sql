-- Certified = the technician's certificate was accepted by an admin (kept on the row for matching)
ALTER TABLE "Technician" ADD COLUMN IF NOT EXISTS "isCertified" BOOLEAN NOT NULL DEFAULT false;

DO $$ BEGIN
    CREATE TYPE "DocumentType" AS ENUM ('ID_CARD', 'CERTIFICATE', 'SELFIE');
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;
DO $$ BEGIN
    CREATE TYPE "DocumentStatus" AS ENUM ('PENDING', 'ACCEPTED', 'REUPLOAD');
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

-- Verification documents: one of each type per technician; a new upload replaces the old one
CREATE TABLE IF NOT EXISTS "TechnicianDocument" (
    "id" TEXT NOT NULL,
    "technicianId" TEXT NOT NULL,
    "type" "DocumentType" NOT NULL,
    "url" TEXT NOT NULL,
    "status" "DocumentStatus" NOT NULL DEFAULT 'PENDING',
    "note" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "reviewedAt" TIMESTAMP(3),
    CONSTRAINT "TechnicianDocument_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS "TechnicianDocument_technicianId_type_key" ON "TechnicianDocument"("technicianId", "type");
ALTER TABLE "TechnicianDocument" ADD CONSTRAINT "TechnicianDocument_technicianId_fkey"
    FOREIGN KEY ("technicianId") REFERENCES "Technician"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- Price adjustments on top of each category's standard price (one row, edited by admins)
CREATE TABLE IF NOT EXISTS "PricingSettings" (
    "id" INTEGER NOT NULL DEFAULT 1,
    "certifiedPct" DOUBLE PRECISION NOT NULL DEFAULT 15,
    "topRatedPct" DOUBLE PRECISION NOT NULL DEFAULT 10,
    "topRatedMinRating" DOUBLE PRECISION NOT NULL DEFAULT 4.8,
    "topRatedMinReviews" INTEGER NOT NULL DEFAULT 20,
    "newTechPct" DOUBLE PRECISION NOT NULL DEFAULT -10,
    "newTechMaxJobs" INTEGER NOT NULL DEFAULT 5,
    "maxTotalPct" DOUBLE PRECISION NOT NULL DEFAULT 25,
    "updatedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "PricingSettings_pkey" PRIMARY KEY ("id")
);
INSERT INTO "PricingSettings" ("id") VALUES (1) ON CONFLICT ("id") DO NOTHING;

-- Paid profile boosts (through Midtrans): the technician shows a Promoted badge while one is running
CREATE TABLE IF NOT EXISTS "Promotion" (
    "id" TEXT NOT NULL,
    "technicianId" TEXT NOT NULL,
    "plan" TEXT NOT NULL,
    "days" INTEGER NOT NULL,
    "price" DOUBLE PRECISION NOT NULL,
    "status" "PaymentStatus" NOT NULL DEFAULT 'PENDING',
    "orderId" TEXT NOT NULL,
    "redirectUrl" TEXT,
    "method" TEXT,
    "startsAt" TIMESTAMP(3),
    "endsAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "Promotion_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS "Promotion_orderId_key" ON "Promotion"("orderId");
CREATE INDEX IF NOT EXISTS "Promotion_technicianId_idx" ON "Promotion"("technicianId");
ALTER TABLE "Promotion" ADD CONSTRAINT "Promotion_technicianId_fkey"
    FOREIGN KEY ("technicianId") REFERENCES "Technician"("id") ON DELETE CASCADE ON UPDATE CASCADE;
