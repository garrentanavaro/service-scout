import multer from 'multer';
import path from 'path';

// Kept in memory, then StorageService puts it in the uploads/ folder or in Supabase Storage
const storage = multer.memoryStorage();

/** A name nobody can guess from another upload. */
export const uploadName = (originalName: string) =>
  `${Date.now()}-${Math.round(Math.random() * 1e9)}${path.extname(originalName).toLowerCase()}`;

const fileFilter = (_req: any, file: Express.Multer.File, cb: multer.FileFilterCallback) => {
  const allowed = ['image/jpeg', 'image/jpg', 'image/png'];
  if (allowed.includes(file.mimetype)) cb(null, true);
  else cb(new Error('Only JPG and PNG files are allowed'));
};

export const upload = multer({
  storage,
  fileFilter,
  limits: { fileSize: 5 * 1024 * 1024 }, // 5MB
});
