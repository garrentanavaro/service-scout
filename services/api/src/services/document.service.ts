import { PrismaClient, DocumentType } from '@prisma/client';
const prisma = new PrismaClient();

/** T8: what an admin needs before approving. The certificate and portfolio are optional. */
export const REQUIRED_DOCUMENTS: DocumentType[] = ['ID_CARD', 'SELFIE', 'TOOLS'];

export class DocumentService {
  private static async technicianId(userId: string) {
    const tech = await prisma.technician.findUnique({ where: { userId }, select: { id: true } });
    if (!tech) throw { code: 'NOT_FOUND', message: 'Technician profile not found' };
    return tech.id;
  }

  /** T8: the technician's documents (ID card, certificate, selfie), whichever were uploaded. */
  static async list(userId: string) {
    const technicianId = await this.technicianId(userId);
    return prisma.technicianDocument.findMany({ where: { technicianId }, orderBy: { type: 'asc' } });
  }

  /** Uploads (or replaces) one document; it goes back to review. A new certificate drops Certified until accepted. */
  static async upload(userId: string, type: DocumentType, url: string) {
    const technicianId = await this.technicianId(userId);
    const data = { url, status: 'PENDING' as const, note: null, reviewedAt: null, createdAt: new Date() };
    const [document] = await prisma.$transaction([
      prisma.technicianDocument.upsert({
        where: { technicianId_type: { technicianId, type } },
        create: { technicianId, type, ...data },
        update: data,
      }),
      ...(type === 'CERTIFICATE' ? [prisma.technician.update({ where: { id: technicianId }, data: { isCertified: false } })] : []),
    ]);
    return document;
  }

  /** T8 "Submit for review": every required document is uploaded and none is waiting for a new photo. */
  static async submit(userId: string) {
    const technicianId = await this.technicianId(userId);
    const docs = await prisma.technicianDocument.findMany({ where: { technicianId, type: { in: REQUIRED_DOCUMENTS } } });
    const ready = REQUIRED_DOCUMENTS.every(type => docs.some(d => d.type === type && d.status !== 'REUPLOAD'));
    if (!ready) throw { code: 'BAD_REQUEST', message: 'Upload your ID card, a selfie with it and a photo of your tools first' };
    const tech = await prisma.technician.update({ where: { id: technicianId }, data: { documentsSubmittedAt: new Date() } });
    return { documentsSubmittedAt: tech.documentsSubmittedAt };
  }

  /** Admin (AD3): accept a document or ask for a new one. An accepted certificate makes the technician Certified. */
  static async review(documentId: string, status: 'ACCEPTED' | 'REUPLOAD', note?: string | null) {
    const doc = await prisma.technicianDocument.findUnique({ where: { id: documentId } });
    if (!doc) throw { code: 'NOT_FOUND', message: 'Document not found' };
    if (status === 'REUPLOAD' && !note?.trim()) throw { code: 'BAD_REQUEST', message: 'Say what needs to change' };
    const [document] = await prisma.$transaction([
      prisma.technicianDocument.update({
        where: { id: documentId },
        data: { status, note: status === 'REUPLOAD' ? note!.trim() : null, reviewedAt: new Date() },
      }),
      ...(doc.type === 'CERTIFICATE'
        ? [prisma.technician.update({ where: { id: doc.technicianId }, data: { isCertified: status === 'ACCEPTED' } })]
        : []),
    ]);
    return document;
  }
}
