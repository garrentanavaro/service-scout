-- Technician rating and review count now come from the Review table (they used to be seeded numbers)
UPDATE "Technician" t
SET "rating" = COALESCE((SELECT AVG(r."rating")::float FROM "Review" r WHERE r."technicianId" = t."id"), 0),
    "totalReviews" = (SELECT COUNT(*)::int FROM "Review" r WHERE r."technicianId" = t."id");
