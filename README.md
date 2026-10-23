# ServiceScout

ServiceScout is a trusted appliance repair platform that connects homeowners with verified local technicians. Find, compare, and book reliable repair services with transparent pricing and ratings.

📖 **New to the code?** Read the [Project Guide](docs/PROJECT_GUIDE.md). It covers the architecture, data model, booking flow, API endpoints, Android structure and known gaps.

---

## 📱 Tech Stack
- **Backend**: Node.js, Express, Prisma (PostgreSQL)
- **Frontend (Mobile)**: Native Android (Kotlin, Jetpack Compose, Hilt, Retrofit)

---

## 🚀 Current Status & Features

### ✅ Phase 1 & 2: Core Foundation & Authentication
- **Database & API**: PostgreSQL schema setup with Prisma ORM. RESTful API infrastructure.
- **Android Architecture**: Jetpack Compose navigation, Hilt Dependency Injection, and Retrofit setup.
- **Authentication**: JWT-based Auth.
- **Role Management**: Support for three distinct user roles (`CUSTOMER`, `TECHNICIAN`, `ADMIN`).
- **Session Handling**: Token persistence via Android DataStore, auto-login, and secure logout.

### ✅ Phase 3: Customer Core
- **Service Categories**: Public fetching of repair categories (e.g., AC, Washing Machine, Refrigerator) and base prices.
- **Repair Requests**: Customers can submit a repair request describing their issue, attaching a location (GPS coordinates), and a photo URL.
- **Smart Technician Matching**: Based on the customer's repair request, the backend algorithm filters approved technicians and ranks them using distance (Haversine formula) and ratings.
- **Technician Profiles**: Customers can view a matched technician's bio, rating, reviews count, and custom pricing.
- **Hybrid Booking System**: 
  - Customers use a native Time Picker to propose a specific date and time for the service.
  - Bookings are created in a `PENDING_ACCEPTANCE` state instead of immediately locking the technician's schedule.
- **Order Management & History**:
  - **My Requests Dashboard**: Displays active and past repair requests.
  - **Booking Details**: Dedicated screens showing status chips (e.g., `Awaiting Confirmation`, `Reschedule Proposed`, `Scheduled`, `In Progress`).
  - **History**: Full historical view of all customer interactions and costs.
### ✅ Phase 4: Technician & Admin Core
  - **Technician Inbox**: Interface for technicians to view incoming `PENDING_ACCEPTANCE` requests.
  - **Booking Negotiation**: Allow technicians to Accept, Decline, or Propose a new time (`RESCHEDULE_PROPOSED`).
  - **Availability**: Technicians go Online/Offline from the center button in the bottom nav.
  - **Admin Dashboard**: Verify technicians, monitor and cancel bookings, and manage categories, backed by the `/admin` API.
  - **Work location**: Technicians set their location from the phone's GPS, which matching uses for distance.

### ✅ Booking polish (Figma v2, part 1)
- **Time proposal limit**: A technician can suggest a new time at most 3 times per booking. The customer sees "Proposal n/3", and after the last one the technician can only accept or decline.
- **Cancel with a reason**: Customers can say why they cancel a booking (optional).
- **Filter & sort matches**: Sort by recommended, closest, lowest price or top rated, and filter by distance, price and rating.
- **Edit profile**: Customers change their name, phone and password.

### ✅ Forgot password & map picker (Figma v2, part 8)
- **Forgot password**: "Forgot password?" on the login screen sends a 6-digit code (valid 10 minutes, 5 tries), then the user sets a new password and logs in. There's no email service yet: for the demo the code is printed in the API's log.
- **Pick the repair location on a map**: The location chip on a new request opens an OpenStreetMap map with a pin in the middle. Drag the map or search an address; the address under the pin is shown, and the customer can add details for the technician (unit, gate). Customer and technician both see the address on the booking.
- **Requests close when the job ends**: A request now goes Matched → Accepted (technician confirmed) → Completed (job done or check visit closed), instead of staying "matched" forever. Earnings use the time the job actually ended.

### ✅ Maintenance plans (Figma v2, part 7)
- **Plans for customers**: Profile → Maintenance plan lists the plans (for example Home, Family, Business). The customer picks the units to cover, the first visit and the address, sees the saving against booking each visit, and pays once upfront through Midtrans.
- **Top-rated technician**: Once paid, the visits are laid out over the year (4 a year = every 3 months) and the closest technician rated 4.7★ or higher is assigned. If nobody qualifies yet, the plan waits in the Plans tab of top-rated technicians, and the first to take it gets it.
- **Plan visits for technicians**: Jobs → Plans shows each plan's next visit. The technician starts and finishes it with a checklist and a note for the next visit, and earns a share of the plan per finished visit (shown in Earnings).
- **Admin plans**: More → Subscription plans shows subscribers and revenue, and lets admins add or edit plans and pause new sign-ups.

### ✅ Verification, pricing & boost (Figma v2, part 6)
- **Verification documents**: Technicians upload their ID card, skill certificate and a selfie with their ID. Admins open each photo, accept it or ask for a new one with a note.
- **Certified badge**: An accepted certificate makes the technician Certified, shown on Matches, the technician profile and the admin review.
- **Prices from rules**: Admins set a standard price per service. Each technician's price is the standard price plus adjustments (certified +15%, top rated +10%, new technician −10%, capped at +25%), rounded to Rp 1.000. Admins change the rules under More → Pricing rules; technicians see their prices on their profile, and customers see how a price is built on the technician profile.
- **Boost**: Verified technicians buy 7 or 30 days of "Promoted" through Midtrans. Promoted technicians get a badge and come first only when ratings are tied, so better-rated technicians still lead.

### ✅ Payments & chat (Figma v2, part 5)
- **Midtrans payment**: After the job (or a stopped check visit) the customer pays on Midtrans's page (QRIS, e-wallet, bank virtual account or card). The booking turns paid only when Midtrans confirms, and a success screen shows the receipt. Runs on the Midtrans Sandbox until the keys are switched to production.
- **Chat**: Customer and technician message each other from the confirmed booking until the job ends, then the chat stays readable. New messages arrive every few seconds while it's open.

### ✅ Extra charges (Figma v2, part 4)
- **Add extra charge**: During a job the technician adds a part or extra work with a price and says whether the job can finish without it.
- **Customer approval**: The customer sees the new total (with the 5% fee) and approves or declines. The job can't be marked complete while a charge waits.
- **Check-fee rule**: Declining a required part stops the job; the customer pays the Rp 50.000 visit & check fee (+5%) and the technician closes it as a check visit.
- **Earnings** now show what the technician keeps, without the platform's 5% fee.

### ✅ UI feedback (22 Oct)
- **Services first**: The category row sits at the top of Home.
- **Saved technicians**: A heart on Matches and on the technician profile saves a technician. Saved technicians appear first in matching and are listed under Profile → Saved technicians.
- **Appearance**: Light, Dark or System default, from the profile of every role.
- **Roomier cards** on the booking detail screen and in stacked lists.

### ✅ Field work (Figma v2, part 3)
- **On the way**: The technician taps "I'm on the way" and their phone shares its location while the job screen is open.
- **Live tracking**: The customer follows the technician on an OpenStreetMap map with a rough arrival time.
- **Status history**: Each step of a booking shows when it happened.
- **Finish-job report**: The technician lists what they did, adds a note and before/after photos; the customer sees it on the finished booking.

### ✅ Admin users & suspension (Figma v2, part 2)
- **Users (AD7)**: Admins browse and search customers and technicians, and open a detail with stats and recent bookings.
- **Timed suspension**: Suspend an account for 1 minute up to 30 days, a custom time, or indefinitely. It lifts itself when the time is up, or an admin lifts it early. Suspended users can't log in, and a suspended technician goes offline.

### ✅ UI Redesign (Figma v1)
The whole Android app now follows the ServiceScout design system (`DESIGN.md` in the project root, frames in `docs/design/frames`).
- **Design system**: Color, type, shape, and spacing tokens in `ui/theme`, using Instrument Sans and Newsreader (licenses in `docs/licenses`). Light mode only.
- **Shared components**: Spheres, floating cards, stacked cards, status chips, bottom sheets, toasts, and a bottom nav with a center action button (`ui/components`).
- **Screens**: Auth (splash, onboarding, login, register), Customer (C1–C11), Technician (T1–T7), and Admin (AD1–AD8).
- **Motion**: Screen transitions, count-up numbers, and pulsing loaders. Loaders and count-ups stop animating when the system's reduced-motion setting is on.
- **Launcher icon**: Adaptive beaver-head mark. To regenerate it, run `docs/design/brand/launcher_mark.py`.

---

## 🛠️ Upcoming Phases

### ⏳ Phase 5: Push Notifications
- Integration with Firebase Cloud Messaging (FCM) to alert customers and technicians of booking status changes in real-time.

### ✅ Reviews (Phase 6, part 1)
- Customers rate a completed job (1–5 stars, optional comment) from the booking detail screen.
- A technician's rating and review count are recalculated from real reviews; technicians see each job's rating under Earnings.

### ⏳ Demo data and release
- Demo seed data, a configurable API address for a release build, and the final guide.

---

## ⚙️ Running Locally

### Database
PostgreSQL runs in Docker:
```bash
docker compose up -d
```

### Payments (Midtrans)
Add your sandbox keys to `services/api/.env`:
```
MIDTRANS_SERVER_KEY=SB-Mid-server-...
MIDTRANS_CLIENT_KEY=SB-Mid-client-...
MIDTRANS_IS_PRODUCTION=false
```
### Forgot password (demo)
The 6-digit code is printed in the API's terminal, e.g. `[password reset] code for rina@example.com: 481920`. Sending it by email (for example SMTP with nodemailer) is still to be decided.

### Address search
The map picker searches through the API (`/geo`), which calls OpenStreetMap's Nominatim at most once per second and caches answers. Set `NOMINATIM_USER_AGENT` in `services/api/.env` to identify your deployment (Nominatim's usage policy asks for it).

For the webhook, set `https://<your-public-api>/payments/midtrans/notification` as the Payment Notification URL in the Midtrans dashboard. Without a public URL, payments still complete: the app checks the status with the server when you return to the booking.

### Backend
```bash
cd services/api
npm install
# Set your DATABASE_URL in .env
npx prisma migrate dev
npm run prisma:seed   # test customer, technician and admin accounts (see prisma/seed.ts)
npm run dev
```

### Android
Open `apps/android` in Android Studio and build the project, or run via Gradle:
```bash
cd apps/android
./gradlew :app:assembleDebug
```
