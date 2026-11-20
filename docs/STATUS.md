# ServiceScout: status project dan tech stack

Ringkasan untuk siapa pun yang baru membuka repo ini: aplikasinya apa, sudah sampai mana, dibangun pakai apa, dan dokumen mana yang dibaca untuk apa. Diperbarui 20 Nov 2026.

## Ringkasnya

ServiceScout menghubungkan pemilik rumah di Jakarta dengan teknisi servis terverifikasi (AC, mesin cuci, kulkas, water heater). Customer menjelaskan kerusakan, melihat maksimal 3 teknisi yang cocok beserta harganya, booking, melacak teknisi di peta, lalu membayar di aplikasi. Satu aplikasi Android untuk tiga peran: **customer**, **teknisi**, dan **admin**.

**Status: semua fitur di rencana sudah selesai, dites, dan berjalan online.**

| | |
|---|---|
| API online | `https://service-scout-kappa.vercel.app` (cek: buka `/config`) |
| APK untuk dibagikan | build debug dengan `servicescout.devApiUrl` mengarah ke API online (lihat [DEPLOY.md](DEPLOY.md) bagian 4) |
| Akun demo | `rina@` (customer), `budi@` / `andi@` (teknisi), `admin@` + `demo.servicescout.id`, password `demo1234` |
| Tes otomatis | 83+ tes API (Vitest), 31 unit test Android, jalan otomatis di GitHub Actions setiap push |

## Tech stack

| Bagian | Teknologi | Dipakai untuk |
|---|---|---|
| Aplikasi Android | Kotlin, Jetpack Compose, Material 3 | Semua layar customer, teknisi, dan admin, mode terang dan gelap |
| | Hilt | Dependency injection (ViewModel, repository, API) |
| | Retrofit + kotlinx.serialization | Memanggil API |
| | DataStore | Token login, pengaturan tampilan, tanda notifikasi "sudah dibaca" |
| | Coil | Menampilkan foto (profil, dokumen, foto kerusakan) |
| | osmdroid (OpenStreetMap) | Peta pilih lokasi dan live tracking teknisi |
| | Firebase Cloud Messaging | Menerima push notification saat aplikasi tertutup |
| API (backend) | Node.js 20, Express, TypeScript | Semua aturan bisnis: login, matching, harga, booking, pembayaran, paket |
| | Prisma (ORM) + Zod | Akses database dan validasi input |
| | JWT + bcrypt | Login dan password |
| | firebase-admin | Mengirim push notification |
| | nodemailer | Email kode reset password (aktif kalau SMTP diisi) |
| Database | PostgreSQL | Semua data aplikasi |
| Layanan luar | Midtrans Snap (Sandbox) | Pembayaran: QRIS, e-wallet, transfer bank, kartu |
| | Nominatim (OpenStreetMap) | Cari alamat dan reverse geocode, lewat API kita |
| Desain | Figma + `DESIGN.md` | Design system dan semua frame layar |
| Tes & CI | Vitest + supertest, JUnit, GitHub Actions | Tes API dengan database tes, unit test Android |

### Lokal vs online

Kodenya sama persis, yang berbeda hanya tempat menjalankannya (diatur lewat environment variable):

| | Development (laptop) | Online (dipakai teman / demo) |
|---|---|---|
| Database | PostgreSQL di **Docker** (`servicescout-db`) | **Supabase** (PostgreSQL, Singapore) |
| Foto upload | Folder `services/api/uploads/` | **Supabase Storage** (bucket `uploads`) |
| API | `npm run dev` di laptop, port 4000 | **Vercel** (serverless, region Singapore) |
| Aplikasi | Emulator, alamat `http://10.0.2.2:4000/` | APK di HP mana pun, alamat Vercel |
| Push | Firebase (file kunci di `services/api`) | Firebase (isi kunci di env Vercel) |

```mermaid
flowchart LR
  App["Aplikasi Android<br/>(Kotlin, Compose)"] -->|HTTPS + JWT| API["API Express<br/>laptop / Vercel"]
  API -->|Prisma| DB[("PostgreSQL<br/>Docker / Supabase")]
  API -->|foto| Files["uploads/ atau<br/>Supabase Storage"]
  API -->|bayar| Midtrans["Midtrans Snap"]
  API -->|push| FCM["Firebase Cloud Messaging"]
  FCM --> App
  API -->|cari alamat| OSM["Nominatim (OSM)"]
```

Aplikasi tidak pernah bicara langsung ke database: semuanya lewat API, karena di API-lah aturan bisnis dan kunci rahasia (Midtrans, Firebase, Supabase) disimpan.

## Progress per fase

Semua fase sudah selesai. Detail setiap fase ada di riwayat commit dan di [PROJECT_GUIDE.md](PROJECT_GUIDE.md).

| Fase | Isi | Status |
|---|---|---|
| 0 | Fitur review (rating teknisi dari ulasan) | ✅ |
| 1 | Alur booking: batas 3x usulan jam, cancel dengan alasan, matches kosong, filter & sort | ✅ |
| 2 | Admin kelola user + suspend (berdurasi atau permanen) | ✅ |
| 3 | Kerja di lapangan: on the way, riwayat status, live tracking, laporan selesai dengan foto | ✅ |
| 4 | Biaya tambahan + aturan tolak (berhenti di biaya cek Rp 50.000) | ✅ |
| 5 | Pembayaran Midtrans + chat customer–teknisi | ✅ |
| 6 | Verifikasi dokumen, badge Certified, aturan harga, boost teknisi | ✅ |
| 7 | Paket maintenance (langganan) | ✅ |
| 8 | Lupa password, pilih lokasi di peta, polish | ✅ |
| 9 | Data demo, dashboard pendapatan, persiapan rilis | ✅ |
| 10 | Fondasi tes otomatis + CI | ✅ |
| 11 | Polish kecil, layar Help | ✅ |
| 12 | Foto profil, alamat tersimpan, radius matching 10 → 25 km | ✅ |
| 13 | Paket lanjutan: reschedule kunjungan, chat paket | ✅ |
| 14 | Email kode reset password (butuh SMTP, lihat "Belum / sengaja tidak") | ✅ kode |
| 15 | Push notification + "Notify me" di layar matches kosong | ✅ |
| 16 | Disamakan dengan Figma (18 layar), lalu dokumen T8, Verified badge + Promoted, AD9, hemat di paket | ✅ |
| 17 | Perpanjang paket + Renewal % di admin, portfolio sampai 6 foto, frame Figma untuk layar baru | ✅ |
| Online | Supabase (database + foto), Vercel (API), APK yang memanggil API online | ✅ |

## Model bisnis di dalam aplikasi

| Sumber pendapatan / bagian BMC | Fitur yang membuktikan |
|---|---|
| Komisi 12% dari bagian teknisi (8% dari biaya cek), tanpa biaya booking untuk customer | Harga di matching dan booking, rincian pendapatan teknisi, pendapatan di dashboard admin |
| Boost teknisi: Promoted Rp 25.000/minggu, Verified badge Rp 49.000/tahun | Layar T9 Boost, label Promoted / Verified di matching |
| Paket maintenance (pendapatan berulang) | C15 Plans, checkout, My plan, perpanjang, Renewal % di AD10 |
| Kepercayaan (value proposition) | Verifikasi dokumen, badge Certified, rating dari ulasan, harga transparan |
| Hubungan dengan pelanggan | Push notification, chat, layar Help |

Angka harga paket dan boost masih contoh dari Figma; aturan harga dan paket bisa diubah admin dari aplikasi (AD9, AD10).

## Belum / sengaja tidak dibuat

- **Email lupa password online**: kodenya siap, tapi SMTP belum diisi di Vercel, jadi email tidak terkirim. Isi `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS`, `MAIL_FROM` (Gmail App Password atau Brevo) lalu redeploy.
- **Batal langganan**: tidak ada di Figma.
- **Perpanjangan otomatis**: paket diperpanjang manual oleh customer dari My plan (30 hari sebelum sampai 30 hari setelah habis), tidak ditagih otomatis.
- **Play Store**: belum diunggah (perlu keystore, akun developer US$25, privacy policy). Untuk dibagikan cukup APK debug.
- **Hanya Android**, belum ada iOS.
- **Date/time picker** bawaan Android tetap terang di mode gelap.

## Hal yang perlu diingat

- **Supabase di-pause** setelah sekitar seminggu tidak dipakai. Sebelum demo: buka dashboard Supabase, klik Resume kalau perlu.
- **Vercel deploy otomatis** setiap push ke `main`, termasuk migration database.
- **Rahasia tidak di-commit**: `services/api/.env`, `firebase-service-account.json`, `google-services.json`, `apps/android/local.properties`. Nilai online diisi di dashboard Vercel.
- **Akun demo** (termasuk admin) memakai password yang tertulis di README. Ganti kalau repo-nya publik.
- **Kembali ke development lokal**: hapus baris `servicescout.devApiUrl` di `apps/android/local.properties`, nyalakan Docker, `npm run dev` di `services/api`.

## Peta dokumen

| Mau... | Baca |
|---|---|
| Gambaran cepat dan fitur | [README](../README.md) |
| Status dan tech stack (dokumen ini) | `docs/STATUS.md` |
| Menjalankan di laptop langkah demi langkah | [TUTORIAL_RUN.md](TUTORIAL_RUN.md) |
| Arsitektur, data model, semua endpoint, struktur Android | [PROJECT_GUIDE.md](PROJECT_GUIDE.md) |
| Menaruh aplikasi online (Supabase + Vercel) dan membuat APK | [DEPLOY.md](DEPLOY.md) |
| Perbandingan aplikasi dengan Figma | [design/FIGMA_PARITY.md](design/FIGMA_PARITY.md) |
| Screenshot layar aplikasi | `docs/design/screens/` |

## Peta folder

```
service-scout/
├── apps/android/          Aplikasi Android (Kotlin, Compose)
├── services/api/          API Express + Prisma
│   ├── prisma/            Schema, migration, seed data demo
│   ├── src/               Routes, controllers, services (aturan bisnis)
│   ├── test/              Tes otomatis (Vitest)
│   ├── api/ + vercel.json Entry dan konfigurasi Vercel
├── docs/                  Dokumen (lihat peta di atas)
├── docker-compose.yml     Database lokal
├── render.yaml            Alternatif hosting API (Render, butuh kartu)
└── .github/workflows/     CI: tes API dan Android setiap push
```
