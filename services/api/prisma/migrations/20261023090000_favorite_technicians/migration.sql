-- Technicians a customer saved with the heart. Saved technicians are listed first in matching.
CREATE TABLE IF NOT EXISTS "FavoriteTechnician" (
    "customerId" TEXT NOT NULL,
    "technicianId" TEXT NOT NULL,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT "FavoriteTechnician_pkey" PRIMARY KEY ("customerId", "technicianId")
);
CREATE INDEX IF NOT EXISTS "FavoriteTechnician_technicianId_idx" ON "FavoriteTechnician"("technicianId");
ALTER TABLE "FavoriteTechnician" ADD CONSTRAINT "FavoriteTechnician_customerId_fkey"
    FOREIGN KEY ("customerId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "FavoriteTechnician" ADD CONSTRAINT "FavoriteTechnician_technicianId_fkey"
    FOREIGN KEY ("technicianId") REFERENCES "Technician"("id") ON DELETE CASCADE ON UPDATE CASCADE;
