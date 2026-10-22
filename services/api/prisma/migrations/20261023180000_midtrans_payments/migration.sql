-- Payments now go through Midtrans Snap: a payment starts PENDING with an order id and a payment page,
-- and becomes PAID when Midtrans says so. The method is whatever the customer picked on that page.
ALTER TABLE "Payment" ALTER COLUMN "method" DROP NOT NULL;
ALTER TABLE "Payment" ALTER COLUMN "method" TYPE TEXT USING "method"::text;
DROP TYPE IF EXISTS "PaymentMethod";

ALTER TABLE "Payment" ALTER COLUMN "status" SET DEFAULT 'PENDING';
ALTER TABLE "Payment" ALTER COLUMN "paidAt" DROP NOT NULL;
ALTER TABLE "Payment" ALTER COLUMN "paidAt" DROP DEFAULT;

ALTER TABLE "Payment" ADD COLUMN IF NOT EXISTS "provider" TEXT NOT NULL DEFAULT 'MIDTRANS';
ALTER TABLE "Payment" ADD COLUMN IF NOT EXISTS "orderId" TEXT;
ALTER TABLE "Payment" ADD COLUMN IF NOT EXISTS "redirectUrl" TEXT;
ALTER TABLE "Payment" ADD COLUMN IF NOT EXISTS "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE "Payment" ADD COLUMN IF NOT EXISTS "updatedAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- Payments made with the earlier in-app demo keep their PAID status
UPDATE "Payment" SET "provider" = 'DEMO', "orderId" = 'DEMO-' || "id" WHERE "orderId" IS NULL;
ALTER TABLE "Payment" ALTER COLUMN "orderId" SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS "Payment_orderId_key" ON "Payment"("orderId");
