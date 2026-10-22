-- The customer declined a charge the job can't finish without: the visit ends as a paid check
ALTER TYPE "BookingStatus" ADD VALUE IF NOT EXISTS 'STOPPED' AFTER 'IN_PROGRESS';

-- Price of the service itself, before extras and the 5% fee (totals are rebuilt from it)
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "servicePrice" DOUBLE PRECISION NOT NULL DEFAULT 0;
UPDATE "Booking" SET "servicePrice" = ROUND(("totalPrice" / 1.05)::numeric, 2) WHERE "servicePrice" = 0;

DO $$ BEGIN
    CREATE TYPE "ExtraChargeStatus" AS ENUM ('PENDING', 'APPROVED', 'DECLINED');
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

-- Parts or work the technician adds during the job; the customer approves or declines each one
CREATE TABLE IF NOT EXISTS "ExtraCharge" (
    "id" TEXT NOT NULL,
    "bookingId" TEXT NOT NULL,
    "item" TEXT NOT NULL,
    "note" TEXT,
    "amount" DOUBLE PRECISION NOT NULL,
    "required" BOOLEAN NOT NULL DEFAULT false,
    "status" "ExtraChargeStatus" NOT NULL DEFAULT 'PENDING',
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "decidedAt" TIMESTAMP(3),
    CONSTRAINT "ExtraCharge_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS "ExtraCharge_bookingId_idx" ON "ExtraCharge"("bookingId");
ALTER TABLE "ExtraCharge" ADD CONSTRAINT "ExtraCharge_bookingId_fkey"
    FOREIGN KEY ("bookingId") REFERENCES "Booking"("id") ON DELETE RESTRICT ON UPDATE CASCADE;
