-- How a (demo) payment was made
DO $$ BEGIN
    CREATE TYPE "PaymentMethod" AS ENUM ('QRIS', 'EWALLET', 'TRANSFER', 'CASH');
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

-- One payment per booking, made after the job is completed or stopped. Simulated: it is PAID right away.
CREATE TABLE IF NOT EXISTS "Payment" (
    "id" TEXT NOT NULL,
    "bookingId" TEXT NOT NULL,
    "method" "PaymentMethod" NOT NULL,
    "amount" DOUBLE PRECISION NOT NULL,
    "status" "PaymentStatus" NOT NULL DEFAULT 'PAID',
    "paidAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "Payment_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS "Payment_bookingId_key" ON "Payment"("bookingId");
ALTER TABLE "Payment" ADD CONSTRAINT "Payment_bookingId_fkey"
    FOREIGN KEY ("bookingId") REFERENCES "Booking"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- Chat is read newest-after-a-time per booking
CREATE INDEX IF NOT EXISTS "Message_bookingId_createdAt_idx" ON "Message"("bookingId", "createdAt");
