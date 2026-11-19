-- C15 "Renew": another period of the same plan, paid on Midtrans. Each payment is one row.
CREATE TABLE IF NOT EXISTS "SubscriptionRenewal" (
    "id" TEXT NOT NULL,
    "subscriptionId" TEXT NOT NULL,
    "price" DOUBLE PRECISION NOT NULL,
    "visits" INTEGER NOT NULL,
    "status" "PaymentStatus" NOT NULL DEFAULT 'PENDING',
    "orderId" TEXT NOT NULL,
    "redirectUrl" TEXT,
    "method" TEXT,
    "paidAt" TIMESTAMP(3),
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "SubscriptionRenewal_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS "SubscriptionRenewal_orderId_key" ON "SubscriptionRenewal"("orderId");
CREATE INDEX IF NOT EXISTS "SubscriptionRenewal_subscriptionId_idx" ON "SubscriptionRenewal"("subscriptionId");
ALTER TABLE "SubscriptionRenewal" ADD CONSTRAINT "SubscriptionRenewal_subscriptionId_fkey"
    FOREIGN KEY ("subscriptionId") REFERENCES "CustomerSubscription"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- T8 portfolio: up to 6 photos on the one PORTFOLIO document ("url" stays the first one)
ALTER TABLE "TechnicianDocument" ADD COLUMN IF NOT EXISTS "photos" TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[];
