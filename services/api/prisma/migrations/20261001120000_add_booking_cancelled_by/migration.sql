-- Record who cancelled a booking, so a technician decline can be told apart from a customer cancel
ALTER TABLE "Booking" ADD COLUMN IF NOT EXISTS "cancelledBy" "Role";
