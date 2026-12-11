# ServiceScout

ServiceScout connects homeowners in Jakarta with verified repair technicians for ACs, washing machines, refrigerators and water heaters. Customers describe the problem, see up to three matched technicians with clear prices, book a time, follow the technician on a map and pay in the app. Technicians get jobs near them. Customers pay the technician's price with no booking fee; ServiceScout earns a 12% commission from the technician's share (8% on a check fee), plus profile boosts and maintenance plans.

📊 **Where is the project at?** [Status and tech stack](docs/STATUS.md) (Bahasa Indonesia): progress per phase, how the pieces connect locally and online, and which doc to read for what.

📖 **New to the code?** Read the [Project Guide](docs/PROJECT_GUIDE.md): architecture, data model, booking flow, every API endpoint, the Android structure and the known gaps.

🛠️ **Running it for the first time?** Follow the step-by-step [run tutorial](docs/TUTORIAL_RUN.md) (Bahasa Indonesia): installs, setup, demo accounts, a demo script and troubleshooting.

---

## 📱 Tech stack
- **API**: Node.js, Express, Prisma, PostgreSQL, Zod. Payments through Midtrans Snap; maps and address search through OpenStreetMap; push through Firebase Cloud Messaging.
- **Hosting**: Docker for the local database; online, Supabase (database and photo storage) and Vercel (API).
- **Android app**: Kotlin, Jetpack Compose, Hilt, Retrofit + kotlinx.serialization, DataStore, Coil, osmdroid. One app for customers, technicians and admins.
- **Design**: the ServiceScout design system (`DESIGN.md` in the project root, frames in `docs/design/frames`), light and dark.

---

## ✨ Features

### Customers
- **New request**: pick a category, describe the problem, add a photo, and pick the location on a map (search an address, add details for the technician).
- **Matching**: up to three technicians within 10 km (widen to 25 km when nobody is near), saved technicians first, then by rating; filter and sort by distance, price and rating. Badges show Verified, Certified and Promoted, with the technician's photo.
- **Clear prices**: each technician's price is the category's standard price plus rule-based adjustments (certified, top rated, new), shown before booking, with no booking fee on top.
- **Booking**: choose a time; the technician accepts, declines or suggests another time (at most 3 times). Cancel with a reason.
- **On the job**: status history, live tracking while the technician is on the way, chat, extra charges to approve or decline (a declined required part stops the job at the Rp 50.000 check fee), and a finish-job report with photos.
- **Pay and review**: pay through Midtrans (QRIS, e-wallet, bank transfer, card), then rate the job.
- **Maintenance plans**: prepaid plans (for example 4 visits a year) served by a technician rated 4.7★ or higher. Reschedule a visit (the technician confirms) and chat with the plan's technician from My plan.
- **Notifications**: every update from the technician (accepted, new time, on the way, extra charge, done) in one list, with a dot on the bell for new ones.
- **Account**: edit profile with a profile photo, saved addresses (Home, Office...; the default starts the map), saved technicians, appearance (light, dark, system), forgot password.

### Technicians
- Go online or offline, accept new requests, suggest a time, go on the way (shares location), start, add extra charges, finish with a report.
- **Profile**: profile photo (customers see it in matching and on their booking), work location picked on the map.
- **Notifications** (bell on Home): new requests, customers' answers to new times and extra charges, payments.
- **Earnings**: what they keep after ServiceScout's commission (88% of a job and its extras, 92% of a check fee), per job and per plan visit.
- **Grow your business**: upload ID, certificate and selfie for verification (an accepted certificate gives the Certified badge and a higher price), and buy a boost to be promoted in matching.
- **Plan visits**: take plans, run each visit with a checklist and leave notes for the next one, chat with the customer, and accept or decline a new time they ask for.

### Admins
- **Dashboard**: today's bookings, technicians to verify, platform counts, GMV and revenue (fees, boosts, plans).
- **Technicians**: review profiles and documents (accept or ask to re-upload), approve, reject or revoke.
- **Bookings, categories and standard prices, pricing rules, subscription plans, users** (search, timed or indefinite suspension).

---

## 🎬 Demo accounts

`npm run seed:demo` (in `services/api`) creates a ready-made story. Password for all: **`demo1234`**.

| Account | Role | What you'll see |
|---|---|---|
| `rina@demo.servicescout.id` | Customer | Home and Office saved addresses, a booking tomorrow with chat, a job in progress waiting for an extra-charge answer, a new time proposed, a finished job to pay, a paid and reviewed job, a Family plan, a saved technician |
| `budi@demo.servicescout.id` | Technician | Certified and top rated (25 reviews), a new request to accept, a job later today, a plan visit, earnings |
| `andi@demo.servicescout.id` | Technician | A boost running (Promoted) |
| `admin@demo.servicescout.id` | Admin | Two technicians waiting for verification (one with documents), a suspended customer, revenue |

Running it again rebuilds these accounts with fresh dates. Other accounts are left alone. `npm run prisma:seed` keeps creating the older test accounts (`customer@`, `technician@`, `admin@servicescout.com`, password `password123`).

Because these passwords are public, the API treats these accounts as read-only when it runs online (Vercel or Render): the admins can look at everything but not change it, and nobody can change these accounts' passwords. Locally they work fully. To demo admin actions on a deployment, set `ALLOW_DEMO_ADMIN_WRITES=true` there.

---

## ⚙️ Running locally

The short version is below. The [run tutorial](docs/TUTORIAL_RUN.md) walks through it step by step, including a phone instead of the emulator and fixes for common errors.

### 1. Database
Start Docker Desktop, then in the repo root:
```bash
docker compose up -d
```

### 2. API
```bash
cd services/api
npm install
cp .env.example .env        # then fill in the values (see below)
npx prisma migrate deploy
npm run prisma:seed          # categories and test accounts
npm run seed:demo            # the demo story above
npm run dev                  # http://localhost:4000/health
```

What goes in `.env`:
- `DATABASE_URL`: already right for the Docker database.
- `JWT_SECRET`: any long random string.
- **Midtrans**: sandbox keys from the Midtrans dashboard (Settings → Access Keys). For the webhook, set `https://<your-public-api>/payments/midtrans/notification` as the Payment Notification URL; without a public URL, payments still complete because the app asks the server to check when you return.
- **Push notifications** (optional): in a Firebase project, add an Android app with the package `com.servicescout.app`. Put its `google-services.json` in `apps/android/app/`, and a service account key (Project settings → Service accounts) at `services/api/firebase-service-account.json`. Both are git-ignored, and the server key must stay secret. Without them everything else still works.
- `NOMINATIM_USER_AGENT`: identifies the app to OpenStreetMap's address search.
- `SUPPORT_WHATSAPP`, `SUPPORT_EMAIL` (optional): the team's contacts on the app's Help screen. Left empty, Help shows only the common questions.
- **Email** (optional, for password reset codes): `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS` for a mail server, or `MAIL_ETHEREAL=true` for Ethereal's test inbox. For a demo, a free **Mailtrap** sandbox inbox works well (`sandbox.smtp.mailtrap.io`, port 2525, its username and password). Check the setup with `npm run mail:test -- you@example.com`.

**Forgot password without email:** with no email setup, the 6-digit code is printed in the API's terminal, e.g. `[password reset] code for rina@demo.servicescout.id: 481920`. With email set up, codes are only emailed, never logged.

### 3. Android
Open `apps/android` in Android Studio and run it on an emulator, or:
```bash
cd apps/android
./gradlew :app:installDebug
```
Debug builds talk to `http://10.0.2.2:4000/` (the emulator's name for your computer). On a **phone** on the same Wi-Fi, add your computer's address to `apps/android/local.properties`:
```
servicescout.devApiUrl=http://192.168.1.20:4000/
```

---

## 🧪 Tests

```bash
cd services/api && npm test                           # API: needs the Docker database; uses its own servicescout_test database
cd apps/android && ./gradlew :app:testDebugUnitTest   # Android: plain JVM, no emulator
```
Both run on every push through GitHub Actions (`.github/workflows/tests.yml`). The [Project Guide](docs/PROJECT_GUIDE.md#automated-tests) lists what they cover.

---

## 🌐 Running online

To share the app, the API and database go online: Supabase (database and photos) and Vercel (API). [docs/DEPLOY.md](docs/DEPLOY.md) walks through it.

## 🚀 Release build (Play Store)

1. **API address**: deploy the API behind HTTPS and set it in `apps/android/local.properties`:
   ```
   servicescout.apiUrl=https://api.your-domain.com/
   ```
   Release builds only allow HTTPS (`network_security_config.xml`); debug builds keep plain HTTP for local servers.
2. **Signing key**: create it once, then copy `apps/android/keystore.properties.example` to `keystore.properties` and fill in the passwords (both files stay out of git):
   ```bash
   keytool -genkeypair -v -keystore servicescout-release.jks -alias servicescout -keyalg RSA -keysize 2048 -validity 10000
   ```
   Keep the `.jks` and its passwords safe: every update must be signed with the same key.
3. **Build**: `./gradlew :app:bundleRelease` gives `app/build/outputs/bundle/release/app-release.aab` for the Play Console.
4. **Production keys**: `MIDTRANS_IS_PRODUCTION=true` with an approved Midtrans merchant account, a real `JWT_SECRET`, and a public URL for the Midtrans webhook.
5. **Store listing**: a Google Play developer account (US$25, one time), the app icon (already in the app), screenshots, a short description and a privacy policy URL (the app uses location and photos).
