-- AlterEnum: Add new values first (each in its own statement, outside any transaction)
ALTER TYPE "BookingStatus" ADD VALUE IF NOT EXISTS 'PENDING_ACCEPTANCE';
ALTER TYPE "BookingStatus" ADD VALUE IF NOT EXISTS 'RESCHEDULE_PROPOSED';
