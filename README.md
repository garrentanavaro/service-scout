# ServiceScout

ServiceScout is a trusted appliance repair platform that connects homeowners with verified local technicians. Find, compare, and book reliable repair services with transparent pricing and ratings.

---

## 📱 Tech Stack
- **Backend**: Node.js, Express, Prisma (PostgreSQL)
- **Frontend (Mobile)**: Native Android (Kotlin, Jetpack Compose, Hilt, Retrofit)

---

## 🚀 Current Status & Features

### ✅ Phase 1 & 2: Core Foundation & Authentication (Completed)
- **Database & API**: PostgreSQL schema setup with Prisma ORM. RESTful API infrastructure.
- **Android Architecture**: Jetpack Compose navigation, Hilt Dependency Injection, and Retrofit setup.
- **Authentication**: JWT-based Auth.
- **Role Management**: Support for three distinct user roles (`CUSTOMER`, `TECHNICIAN`, `ADMIN`).
- **Session Handling**: Token persistence via Android DataStore, auto-login, and secure logout.

### ✅ Phase 3: Customer Core (Completed)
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

---

## 🛠️ Upcoming Phases

### 🔜 Phase 4: Technician & Admin Core (Next)
- **Technician Inbox**: Interface for technicians to view incoming `PENDING_ACCEPTANCE` requests.
- **Booking Negotiation**: Allow technicians to Accept, Decline, or Propose a new time (`RESCHEDULE_PROPOSED`).
- **Admin Dashboard**: System for administrators to verify technician identities and monitor platform activity.

### ⏳ Phase 5: Push Notifications
- Integration with Firebase Cloud Messaging (FCM) to alert customers and technicians of booking status changes in real-time.

### ⏳ Phase 6: Payments & Reviews
- Secure payment gateway integration.
- Post-service rating and review system.

---

## ⚙️ Running Locally

### Backend
```bash
cd services/api
npm install
# Set your DATABASE_URL in .env
npx prisma migrate dev
npm run dev
```

### Android
Open `apps/android` in Android Studio and build the project, or run via Gradle:
```bash
cd apps/android
./gradlew :app:assembleDebug
```
