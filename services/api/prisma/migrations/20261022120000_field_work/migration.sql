-- The technician is driving to the customer (between SCHEDULED and IN_PROGRESS)
ALTER TYPE "BookingStatus" ADD VALUE IF NOT EXISTS 'ON_THE_WAY' BEFORE 'IN_PROGRESS';

-- Live location while on the way, and the report written when the job is finished
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "techLatitude" DOUBLE PRECISION;
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "techLongitude" DOUBLE PRECISION;
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "techLocationAt" TIMESTAMP(3);
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "completionWork" TEXT[] DEFAULT ARRAY[]::TEXT[];
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "completionNote" TEXT;

-- One row per status change, so the app can show times in the status history
CREATE TABLE IF NOT EXISTS "BookingEvent" (
    "id" TEXT NOT NULL,
    "bookingId" TEXT NOT NULL,
    "type" TEXT NOT NULL,
    "actorRole" "Role",
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "BookingEvent_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS "BookingEvent_bookingId_idx" ON "BookingEvent"("bookingId");
ALTER TABLE "BookingEvent" ADD CONSTRAINT "BookingEvent_bookingId_fkey"
    FOREIGN KEY ("bookingId") REFERENCES "Booking"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- Photos attached to the finished-job report (before / after)
CREATE TABLE IF NOT EXISTS "JobPhoto" (
    "id" TEXT NOT NULL,
    "bookingId" TEXT NOT NULL,
    "url" TEXT NOT NULL,
    "label" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "JobPhoto_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS "JobPhoto_bookingId_idx" ON "JobPhoto"("bookingId");
ALTER TABLE "JobPhoto" ADD CONSTRAINT "JobPhoto_bookingId_fkey"
    FOREIGN KEY ("bookingId") REFERENCES "Booking"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- Existing bookings start their history with the moment they were booked
INSERT INTO "BookingEvent" ("id", "bookingId", "type", "actorRole", "createdAt")
SELECT gen_random_uuid()::text, b."id", 'BOOKED', 'CUSTOMER', b."createdAt"
FROM "Booking" b
WHERE NOT EXISTS (SELECT 1 FROM "BookingEvent" e WHERE e."bookingId" = b."id");
