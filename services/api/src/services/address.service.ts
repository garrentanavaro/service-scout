import { PrismaClient, SavedAddress } from '@prisma/client';
const prisma = new PrismaClient();

export const MAX_SAVED_ADDRESSES = 10;

type AddressInput = { label: string; address: string; note?: string | null; latitude: number; longitude: number; isDefault?: boolean };

const clean = (data: Partial<AddressInput>) => ({
  ...(data.label !== undefined && { label: data.label.trim() }),
  ...(data.address !== undefined && { address: data.address.trim() }),
  ...(data.note !== undefined && { note: data.note?.trim() || null }),
  ...(data.latitude !== undefined && { latitude: data.latitude, longitude: data.longitude }),
});

/** A customer's saved places. The first one is the default; there is always exactly one default while any exist. */
export class AddressService {
  static list(userId: string): Promise<SavedAddress[]> {
    return prisma.savedAddress.findMany({ where: { userId }, orderBy: [{ isDefault: 'desc' }, { createdAt: 'asc' }] });
  }

  static async create(userId: string, data: AddressInput) {
    const count = await prisma.savedAddress.count({ where: { userId } });
    if (count >= MAX_SAVED_ADDRESSES) throw { code: 'BAD_REQUEST', message: `You can save up to ${MAX_SAVED_ADDRESSES} addresses` };
    const makeDefault = count === 0 || data.isDefault === true;
    return prisma.$transaction(async tx => {
      if (makeDefault) await tx.savedAddress.updateMany({ where: { userId }, data: { isDefault: false } });
      return tx.savedAddress.create({ data: { userId, ...(clean(data) as AddressInput), isDefault: makeDefault } });
    });
  }

  static async update(userId: string, id: string, data: Partial<AddressInput>) {
    await this.own(userId, id);
    return prisma.$transaction(async tx => {
      // Only a new default can be set here; the default moves when another address becomes it
      if (data.isDefault === true) await tx.savedAddress.updateMany({ where: { userId }, data: { isDefault: false } });
      return tx.savedAddress.update({ where: { id }, data: { ...clean(data), ...(data.isDefault === true && { isDefault: true }) } });
    });
  }

  static async remove(userId: string, id: string) {
    const address = await this.own(userId, id);
    await prisma.$transaction(async tx => {
      await tx.savedAddress.delete({ where: { id } });
      if (address.isDefault) {
        const next = await tx.savedAddress.findFirst({ where: { userId }, orderBy: { createdAt: 'asc' } });
        if (next) await tx.savedAddress.update({ where: { id: next.id }, data: { isDefault: true } });
      }
    });
  }

  private static async own(userId: string, id: string) {
    const address = await prisma.savedAddress.findUnique({ where: { id } });
    if (!address || address.userId !== userId) throw { code: 'NOT_FOUND', message: 'Address not found' };
    return address;
  }
}
