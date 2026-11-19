# Tutorial: menjalankan ServiceScout

Panduan langkah demi langkah dari laptop kosong sampai aplikasi jalan di emulator, plus skenario demo dan solusi masalah yang sering muncul. Perintah di bawah ditulis untuk **Windows (PowerShell)**; di macOS/Linux perintahnya sama kecuali yang ditandai.

Ringkasnya ada tiga bagian yang harus jalan bersamaan:

| Bagian | Apa | Jalan di |
|---|---|---|
| Database | PostgreSQL | Docker (`servicescout-db`, port 5432) |
| API | Node.js + Express | Terminal (`npm run dev`, port 4000) |
| Aplikasi | Android | Emulator atau HP |

---

## 1. Install dulu (sekali saja)

| Software | Versi | Catatan |
|---|---|---|
| [Git](https://git-scm.com/downloads) | terbaru | |
| [Node.js](https://nodejs.org/) | 20 LTS atau lebih baru | Cek: `node -v` |
| [Docker Desktop](https://www.docker.com/products/docker-desktop/) | terbaru | Di Windows butuh WSL 2 (installer-nya akan menawarkan) |
| [Android Studio](https://developer.android.com/studio) | terbaru | Sudah termasuk JDK 17 dan Android SDK |

Setelah Android Studio terpasang, buat emulator: **More Actions → Virtual Device Manager → Create device** → pilih **Pixel** (misalnya Pixel 6) → system image **API 34** → Finish.

---

## 2. Ambil kode

```bash
git clone <url-repo>
cd service-scout
npm install
```

`npm install` di folder utama sudah meng-install semua paket (repo ini memakai npm workspaces), termasuk untuk `services/api`.

---

## 3. Nyalakan database

1. Buka **Docker Desktop** dan tunggu sampai statusnya *running*.
2. Di folder `service-scout`:

```bash
docker compose up -d
```

Cek dengan `docker ps`: harus ada `servicescout-db` dengan status `(healthy)`. Data database tersimpan di volume Docker, jadi tidak hilang walaupun container dimatikan.

---

## 4. Siapkan dan jalankan API

```bash
cd services/api
```

**a. Buat file `.env`** dari contohnya:

```powershell
Copy-Item .env.example .env
```
(macOS/Linux: `cp .env.example .env`)

Buka `.env` dan isi:

| Variabel | Isi |
|---|---|
| `DATABASE_URL` | Biarkan, sudah cocok dengan database Docker |
| `JWT_SECRET` | Teks acak yang panjang, misalnya hasil `node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"` |
| `MIDTRANS_SERVER_KEY`, `MIDTRANS_CLIENT_KEY` | Key **Sandbox** dari dashboard Midtrans (Settings → Access Keys). Boleh dikosongkan kalau tidak mencoba pembayaran: tombol bayar akan bilang pembayaran belum disiapkan |
| `MIDTRANS_IS_PRODUCTION` | `false` |
| `NOMINATIM_USER_AGENT` | Biarkan |
| `SUPPORT_WHATSAPP`, `SUPPORT_EMAIL` | Opsional. Nomor WhatsApp (format `62812...`, tanpa +) dan email tim untuk layar Help. Kalau kosong, tombol kontaknya tidak muncul |
| `SMTP_...` / `MAIL_ETHEREAL` | Opsional, untuk kirim kode reset password lewat email. Paling gampang untuk demo: daftar gratis di **Mailtrap**, buka Sandbox, lalu isi `SMTP_HOST=sandbox.smtp.mailtrap.io`, `SMTP_PORT=2525`, dan username/password dari Mailtrap. Email masuk ke inbox Mailtrap, tidak terkirim ke siapa pun. Cek dengan `npm run mail:test -- emailkamu@contoh.com`. Kalau kosong, kode dicetak di terminal API |

> `.env` berisi rahasia dan sudah di-gitignore. Jangan pernah di-commit atau dikirim ke chat.

**b. Buat tabel dan isi data:**

```bash
npx prisma migrate deploy
npm run prisma:seed
npm run seed:demo
```

- `migrate deploy` membuat semua tabel.
- `prisma:seed` mengisi kategori dan akun test lama (`customer@`, `technician@`, `admin@servicescout.com`, password `password123`).
- `seed:demo` membuat akun demo sesuai cerita Figma (lihat bagian 6). Harus dijalankan **setelah** `prisma:seed`.

**c. Jalankan API:**

```bash
npm run dev
```

Biarkan terminal ini terbuka. Cek di browser: [http://localhost:4000/health](http://localhost:4000/health) harus menjawab status OK. Kode reset password dan error API juga muncul di terminal ini.

---

## 5. Jalankan aplikasi Android

1. Buka Android Studio → **Open** → pilih folder **`service-scout/apps/android`** (bukan folder utama repo).
2. Tunggu **Gradle sync** selesai (pertama kali bisa beberapa menit karena download).
3. Pilih emulator yang tadi dibuat di toolbar, lalu klik **Run ▶**.

Atau lewat terminal (emulator sudah menyala):

```bash
cd apps/android
./gradlew :app:installDebug
```

Aplikasi debug otomatis memanggil API di `http://10.0.2.2:4000/`, yaitu alamat laptop kamu dilihat dari emulator. Tidak perlu diubah.

**Lokasi di emulator:** beberapa fitur (lokasi request, lokasi kerja teknisi) memakai GPS. Atur dulu di emulator: tombol **⋯ (Extended controls) → Location**, cari "Jakarta", lalu **Set location**.

### Pakai HP sungguhan (opsional)

1. HP dan laptop harus di **Wi-Fi yang sama**.
2. Cari IP laptop: jalankan `ipconfig` dan lihat **IPv4 Address** (misalnya `192.168.1.20`). macOS: `ipconfig getifaddr en0`.
3. Tambahkan ke `apps/android/local.properties` (file ini tidak di-commit):
   ```
   servicescout.devApiUrl=http://192.168.1.20:4000/
   ```
4. Aktifkan **Developer options → USB debugging** di HP, sambungkan kabel, lalu Run dari Android Studio.
5. Kalau HP tidak bisa konek, izinkan Node.js di **Windows Defender Firewall** untuk jaringan Private (biasanya muncul popup saat `npm run dev` pertama kali).

---

## 6. Akun demo

Semua password: **`demo1234`**

| Akun | Peran | Yang bisa ditunjukkan |
|---|---|---|
| `rina@demo.servicescout.id` | Customer | Booking besok + chat, job sedang dikerjakan yang menunggu persetujuan biaya tambahan, usulan jam baru dari teknisi, job selesai yang belum dibayar, job yang sudah dibayar dan direview, paket Family, teknisi favorit |
| `budi@demo.servicescout.id` | Teknisi | Certified + top rated (25 review), request baru untuk di-accept, job sore ini, kunjungan paket, earnings |
| `andi@demo.servicescout.id` | Teknisi | Boost sedang aktif (badge Promoted) |
| `admin@demo.servicescout.id` | Admin | Teknisi menunggu verifikasi (Fajar sudah upload dokumen), customer yang di-suspend, Revenue & GMV |

Mau mengulang demo dari awal? Jalankan lagi `npm run seed:demo`. Hanya akun `@demo.servicescout.id` yang dibuat ulang (dengan tanggal yang disesuaikan ke hari itu); akun lain tidak tersentuh.

---

## 7. Skenario demo (sekitar 10 menit)

**Customer (Rina)**
1. **Home → Services → AC**, tulis keluhan, ketuk chip **Location** → peta langsung mulai di alamat **Home** (alamat tersimpan Rina; ada juga chip **Office**) → **Confirm location** → kirim.
   - Mau coba radius? Cari "Margonda" (Depok, sekitar 16 km) → kirim → muncul **No technicians nearby right now** → **Widen to 25 km** → teknisi muncul.
2. Lihat **Matches**: Budi paling atas (teknisi favorit, Certified), Andi dengan badge **Promoted**. Buka Budi untuk melihat rincian harga (harga standar + penyesuaian).
3. Kembali ke **My requests**:
   - **Washing Machine**: ada permintaan biaya tambahan (kapasitor Rp 85.000) → **Approve** dan lihat total yang berubah.
   - **Refrigerator**: Andi mengusulkan jam baru → terima atau pertahankan jam awal.
   - **Water Heater**: job selesai → **Pay** → Midtrans Sandbox → kartu test `4811 1111 1111 1114`, expiry bebas di masa depan (misalnya `12/30`), CVV `123` → kembali ke aplikasi, status berubah jadi lunas → beri review.
4. **Profile → Maintenance plan**: paket Family dengan kunjungan berikutnya. Ketuk **Reschedule** untuk minta jam baru (teknisi yang mengonfirmasi), dan **Chat** untuk mengobrol dengan teknisi paket.
5. **Profile → Edit profile**: **Change photo** (pilih foto dari galeri) dan **Saved addresses**.

**Teknisi (Budi)**
1. **Home**: request baru dari Hendra → **Accept**.
2. **Jobs → Plans**: kunjungan paket Rina. Kalau Rina baru minta jam baru, ada kartu **New time requested** → **Accept** atau **Decline**. Ikon chat di kartu customer membuka chat paket. Lalu Start visit → Finish visit dengan catatan.
3. **Earnings** dan **Profile** (Your prices, dokumen verifikasi, boost). Ketuk avatar untuk ganti foto, dan **Work location → Update** untuk memindah pin lokasi kerja di peta.

**Admin**
1. **Dashboard**: kartu **Revenue** (fee, boost, paket) dan GMV.
2. **Technicians → Pending → Fajar**: buka dokumen → Accept atau Ask to re-upload → Approve.
3. **More**: Pricing rules (ubah persentase), Subscription plans, Users (customer yang di-suspend).

**Lupa password:** di layar login ketuk **Forgot password?** → masukkan email akun demo → kode 6 digit dikirim ke email (masuk inbox Mailtrap kalau pakai Mailtrap). Kalau email belum diatur, kodenya muncul di terminal API (`[password reset] code for ...`).
**Admin kirim kode reset:** login admin → More → Users → pilih user → **Send password reset email**.

---

## 8. Rutinitas harian

Setelah setup pertama, cukup:

1. Buka Docker Desktop (database ikut menyala otomatis). Kalau belum: `docker compose up -d`.
2. `cd services/api` → `npm run dev`.
3. Run aplikasi dari Android Studio.

**Setelah `git pull`** dari teman satu tim:

```bash
npm install                       # di folder utama, kalau ada paket baru
cd services/api
npx prisma migrate deploy         # kalau ada migration baru
npx prisma generate
npm run seed:demo                 # opsional: segarkan data demo
```

**Push notification (opsional):** butuh dua file dari Firebase, dan keduanya tidak ikut ke Git:

- `apps/android/app/google-services.json`
- `services/api/firebase-service-account.json` (kunci rahasia, jangan dibagikan)

Saat API menyala, log-nya menulis `Push notifications are on`. Kalau file belum ada, tertulis `off` dan fitur lain tetap jalan.

**Menjalankan tes** (sebelum push, atau setelah mengubah aturan bisnis):

```bash
cd services/api
npm test                          # tes API, butuh Docker menyala. Memakai database sendiri (servicescout_test), data demo aman
```

```bash
cd apps/android
./gradlew :app:testDebugUnitTest  # tes Android, tanpa emulator
```

Setiap push ke GitHub juga menjalankan kedua tes ini otomatis (tab **Actions** di repo). Tanda ✅ berarti lolos.

**Selesai kerja** (supaya laptop tidak panas): tutup emulator, hentikan API dengan `Ctrl + C`, lalu `docker compose stop` atau tutup Docker Desktop.

---

## 9. Kalau ada masalah

| Gejala | Penyebab | Solusi |
|---|---|---|
| `P1001: Can't reach database server` | Docker / database belum jalan | Buka Docker Desktop, lalu `docker start servicescout-db` |
| `EADDRINUSE ... port 4000` | API sudah jalan di terminal lain | Tutup terminal lama, atau hentikan proses Node yang memakai port 4000 |
| Aplikasi tidak bisa login / "server error" | API mati atau alamatnya salah | Pastikan `npm run dev` jalan dan `localhost:4000/health` bisa dibuka. Di HP, cek `servicescout.devApiUrl` dan firewall |
| `Category AC is missing` saat `seed:demo` | `prisma:seed` belum dijalankan | `npm run prisma:seed`, lalu `npm run seed:demo` |
| Error Prisma setelah `git pull` (kolom/tabel tidak ada) | Ada migration baru | `npx prisma migrate deploy` lalu `npx prisma generate` |
| Matches kosong | Teknisi offline atau belum punya lokasi | Login sebagai teknisi dan nyalakan tombol tengah (online). Teknisi demo sudah online |
| Tombol bayar: "Payments are not set up" | Key Midtrans kosong | Isi key Sandbox di `.env`, restart API |
| Kode reset password tidak datang | Email belum diatur, atau pengaturan SMTP salah | Tanpa email: kodenya ada di terminal API. Dengan email: jalankan `npm run mail:test -- emailkamu@contoh.com` dan baca pesan error-nya. Jaringan tertentu memblokir Ethereal, jadi pakai Mailtrap |
| Peta abu-abu / alamat tidak muncul | Emulator tidak ada internet, atau server peta sedang sibuk | Cek internet emulator, tunggu sebentar lalu geser peta lagi |
| Gradle sync gagal | JDK salah | Android Studio → Settings → Build Tools → Gradle → Gradle JDK: pilih JDK 17 bawaan Android Studio |
| Emulator lambat / "System UI isn't responding" | Laptop kekurangan RAM/CPU | Pilih **Wait**, tutup aplikasi lain, atau di Device Manager kurangi RAM emulator dan matikan animasi boot |
| Docker Desktop langsung error saat dibuka, pesannya menyebut `dockerInference` atau `engine.sock` ("The file cannot be accessed by the system") | File socket Windows rusak (sering terjadi di laptop ini) | **Jangan klik "Reset to factory defaults"**. Pilih Quit, **restart laptop**, lalu buka Docker Desktop lagi |
| `npm test` gagal: `Can't reach database server` | Docker belum jalan | Nyalakan Docker Desktop dulu, lalu ulangi |
| Ingin data bersih total | | `docker compose down -v` **menghapus semua data**, lalu ulangi langkah 3–4 |

---

Detail teknis (arsitektur, semua endpoint, struktur aplikasi, known gaps) ada di [PROJECT_GUIDE.md](PROJECT_GUIDE.md). Langkah rilis ke Play Store ada di [README](../README.md#-release-build-play-store).
