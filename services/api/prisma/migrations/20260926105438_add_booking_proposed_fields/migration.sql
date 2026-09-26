-- Add proposedAt and proposedBy fields to Booking
-- (Enum values PENDING_ACCEPTANCE and RESCHEDULE_PROPOSED were added in the previous migration)
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "proposedAt" TIMESTAMP(3);
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "proposedBy" TEXT;
ALTER TABLE "Booking" ALTER COLUMN "status" SET DEFAULT 'PENDING_ACCEPTANCE';
