-- T8: two more documents (Figma): a photo of the tools and workspace (required) and a portfolio (optional)
ALTER TYPE "DocumentType" ADD VALUE IF NOT EXISTS 'TOOLS';
ALTER TYPE "DocumentType" ADD VALUE IF NOT EXISTS 'PORTFOLIO';

-- T8 "Submit for review": when the technician said their documents are ready
ALTER TABLE "Technician" ADD COLUMN IF NOT EXISTS "documentsSubmittedAt" TIMESTAMP(3);
