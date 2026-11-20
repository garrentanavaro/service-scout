import fs from 'fs';
import path from 'path';

/**
 * Where uploaded photos live. Locally: the uploads/ folder. Online: Supabase Storage, because a hosted
 * server's disk is wiped on every restart. Either way the app stores and shows "/uploads/<name>":
 * the API serves that path from the folder, or redirects it to the Storage file.
 */
const LOCAL_DIR = path.join(__dirname, '../../uploads');

function supabase() {
  const url = process.env.SUPABASE_URL?.replace(/\/+$/, '');
  const key = process.env.SUPABASE_SERVICE_ROLE_KEY;
  if (!url || !key) return null;
  return { url, key, bucket: process.env.SUPABASE_BUCKET || 'uploads' };
}

let bucketReady = false;

export class StorageService {
  static get mode() { return supabase() ? 'supabase' : 'local'; }

  static localDir() {
    if (!fs.existsSync(LOCAL_DIR)) fs.mkdirSync(LOCAL_DIR, { recursive: true });
    return LOCAL_DIR;
  }

  /** Saves the photo and returns the path the app stores, e.g. "/uploads/1700000000-123.jpg". */
  static async save(name: string, data: Buffer, contentType: string): Promise<string> {
    const remote = supabase();
    if (!remote) {
      await fs.promises.writeFile(path.join(this.localDir(), name), data);
      return `/uploads/${name}`;
    }
    await this.ensureBucket(remote);
    const res = await fetch(`${remote.url}/storage/v1/object/${remote.bucket}/${encodeURIComponent(name)}`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${remote.key}`, apikey: remote.key, 'Content-Type': contentType, 'x-upsert': 'true' },
      body: new Uint8Array(data),
    });
    if (!res.ok) throw { code: 'UPLOAD_FAILED', message: 'Could not save the photo. Please try again.', status: 502 };
    return `/uploads/${name}`;
  }

  /** Where "/uploads/<name>" really is when photos live in Supabase Storage; null when they're local. */
  static publicUrl(name: string): string | null {
    const remote = supabase();
    return remote ? `${remote.url}/storage/v1/object/public/${remote.bucket}/${encodeURIComponent(name)}` : null;
  }

  /** Creates the public bucket the first time a photo is saved (an existing one is fine). */
  private static async ensureBucket(remote: { url: string; key: string; bucket: string }) {
    if (bucketReady) return;
    const res = await fetch(`${remote.url}/storage/v1/bucket`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${remote.key}`, apikey: remote.key, 'Content-Type': 'application/json' },
      body: JSON.stringify({ id: remote.bucket, name: remote.bucket, public: true }),
    });
    // 400/409 = it already exists
    if (res.ok || res.status === 400 || res.status === 409) bucketReady = true;
  }
}
