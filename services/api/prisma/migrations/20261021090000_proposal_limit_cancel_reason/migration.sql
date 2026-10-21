-- How many times the technician has proposed a new time (capped by the API), and why a customer cancelled
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "proposalCount" INTEGER NOT NULL DEFAULT 0;
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "cancelReason" TEXT;
