-- Requests used to stay MATCHED after their job ended. Close the finished ones
-- (a completed job, or a stopped job closed as a check visit)...
UPDATE "RepairRequest" r SET "status" = 'COMPLETED'
WHERE r."status" IN ('MATCHED', 'ACCEPTED') AND EXISTS (
    SELECT 1 FROM "Booking" b
    WHERE b."repairRequestId" = r."id"
      AND (b."status" = 'COMPLETED'
           OR (b."status" = 'STOPPED' AND EXISTS (SELECT 1 FROM "BookingEvent" e WHERE e."bookingId" = b."id" AND e."type" = 'CHECK_CLOSED')))
);
-- ...and mark the ones a technician accepted (ACCEPTED was never set before)
UPDATE "RepairRequest" r SET "status" = 'ACCEPTED'
WHERE r."status" = 'MATCHED' AND EXISTS (
    SELECT 1 FROM "Booking" b
    WHERE b."repairRequestId" = r."id" AND b."status" IN ('SCHEDULED', 'ON_THE_WAY', 'IN_PROGRESS', 'STOPPED')
);
