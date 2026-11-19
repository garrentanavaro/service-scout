# ServiceScout Project Guide

This guide explains how ServiceScout works, from the database up to the screens. Read it top to bottom once, then use it as a map when you change something. For setup commands, see the [README](../README.md).

**Contents**
1. [What the product does](#1-what-the-product-does)
2. [Repository map](#2-repository-map)
3. [How the pieces fit together](#3-how-the-pieces-fit-together)
4. [Data model](#4-data-model)
5. [The core flow: from broken appliance to finished job](#5-the-core-flow-from-broken-appliance-to-finished-job)
6. [Statuses](#6-statuses)
7. [Backend (services/api)](#7-backend-servicesapi)
8. [Android app (apps/android)](#8-android-app-appsandroid)
9. [Design system](#9-design-system)
10. [Running and testing locally](#10-running-and-testing-locally)
11. [Known gaps and gotchas](#11-known-gaps-and-gotchas)
12. [Suggested reading order](#12-suggested-reading-order)

---

## 1. What the product does

ServiceScout connects homeowners in Jakarta with verified appliance repair technicians (AC, washing machine, refrigerator, water heater). There are three roles:

| Role | What they do in the app |
|---|---|
| **Customer** | Describes a problem, gets matched with up to 3 technicians, picks one and proposes a visit time, and follows the job until it is done. |
| **Technician** | Goes online to receive requests, accepts, declines or proposes another time, then starts and completes the job. Sees earnings. |
| **Admin** | Verifies new technicians, watches all bookings (and cancels stuck ones), and manages service categories. |

The booking is a negotiation, not an instant lock: the customer proposes a time, and the technician has to accept it (or counter with a new time) before the job is scheduled.

---

## 2. Repository map

This is an npm workspaces monorepo (`package.json` at the root lists `apps/*`, `services/*` and `packages/*`).

```
service-scout/
├── apps/android/              Native Android app (Kotlin + Jetpack Compose)
│   └── app/src/
│       ├── main/java/com/servicescout/app/   Source code (see §8)
│       ├── main/res/                          Strings, fonts, launcher icons, XML theme
│       └── test/                              Unit tests (JVM, no emulator)
├── services/api/              Backend REST API (Node + Express + Prisma)
│   ├── prisma/
│   │   ├── schema.prisma      Database schema (source of truth for tables)
│   │   ├── migrations/        SQL migrations, applied in order
│   │   └── seed.ts            Test accounts, categories and sample data
│   ├── src/                   API source code (see §7); app.ts builds the Express app, index.ts starts it
│   ├── test/                  Integration tests (Vitest + supertest, own database)
│   ├── uploads/               Uploaded photos: repair requests and job reports (served at /uploads, not tracked in git)
│   └── test_*.js              Manual scripts used to reproduce bugs, not a test suite
├── packages/shared/           Placeholder shared TS package (only exports APP_NAME)
├── docs/
│   ├── PROJECT_GUIDE.md       This file
│   ├── design/frames/         PNG exports of every Figma screen (auth, customer, technician, admin)
│   ├── design/brand/          Logo, launcher icon and its generator script
│   └── licenses/              Font licenses (Instrument Sans, Newsreader)
├── .github/workflows/tests.yml  Runs both test suites on every push (GitHub Actions)
├── docker-compose.yml         PostgreSQL 16 container for local development
├── .env.example               Template for services/api/.env
└── fix_kt_files.js (+ setup_phase*.js, local only and gitignored)
                               One-off scaffolding scripts from early phases. They generated
                               the first version of the code and are not part of the build.
```

Two more design documents live one level up, in the project root folder (outside the git repo): `DESIGN.md` (the visual design system) and `FIGMA_BRIEF.md` (the screen-by-screen brief used to draw the Figma file).

---

## 3. How the pieces fit together

```mermaid
flowchart LR
    subgraph Phone["Android app"]
        UI["Compose screens"] --> VM["ViewModels"]
        VM --> Repo["Repositories"]
        Repo --> Retrofit["Retrofit + OkHttp<br/>(AuthInterceptor adds the JWT)"]
        Repo --> DS[("DataStore<br/>token, onboarding flag")]
    end

    Retrofit -- "HTTP JSON<br/>10.0.2.2:4000" --> API

    subgraph Server["services/api"]
        API["Express routes"] --> MW["auth + role middleware<br/>Zod validation"]
        MW --> Ctrl["Controllers"]
        Ctrl --> Svc["Services<br/>(business rules)"]
        Svc --> Prisma["Prisma Client"]
        Ctrl --> Files[("uploads/ folder")]
    end

    Prisma --> DB[("PostgreSQL 16<br/>Docker: servicescout-db")]
```

- The phone never talks to the database. Everything goes through the API.
- `10.0.2.2` is how the Android emulator reaches `localhost` on your computer. A phone on the same Wi-Fi uses your computer's LAN IP instead, set as `servicescout.devApiUrl` (see [§10](#10-running-and-testing-locally)).
- The API is stateless. The only session state is the JWT stored on the phone.

---

## 4. Data model

The schema lives in `services/api/prisma/schema.prisma`.

```mermaid
erDiagram
    User ||--o| Technician : "has profile (if role = TECHNICIAN)"
    User ||--o{ RepairRequest : "creates (customer)"
    User ||--o{ Booking : "books (customer)"
    Technician ||--o{ TechnicianService : offers
    ServiceCategory ||--o{ TechnicianService : "offered by"
    ServiceCategory ||--o{ RepairRequest : "category of"
    RepairRequest ||--o{ Booking : "has attempts"
    Technician ||--o{ Booking : "assigned to"
    Booking ||--o| Review : "reviewed in"
    Booking ||--o{ Message : "chat"
    Booking ||--o{ BookingEvent : "status history"
    Booking ||--o{ JobPhoto : "report photos"
    Booking ||--o{ ExtraCharge : "parts added during the job"
    Booking ||--o| Payment : "Midtrans payment"
    User ||--o{ PasswordReset : "forgot password codes"
    User ||--o{ FavoriteTechnician : "saves (customer)"
    User ||--o{ SavedAddress : "Home, Office... (customer)"
    Technician ||--o{ FavoriteTechnician : "saved by"
    Technician ||--o{ TechnicianDocument : "ID card, certificate, selfie"
    Technician ||--o{ Promotion : "paid boosts"
    SubscriptionPlan ||--o{ CustomerSubscription : "bought as"
    User ||--o{ CustomerSubscription : "subscribes (customer)"
    Technician ||--o{ CustomerSubscription : "serves (rated 4.7+)"
    CustomerSubscription ||--o{ PlanVisit : "visits"

    User {
        uuid id
        string email "unique"
        string phone "unique"
        string passwordHash
        string name
        Role role "CUSTOMER | TECHNICIAN | ADMIN"
        datetime suspendedUntil "end of a timed suspension"
        bool suspendedIndefinitely
        string suspensionReason
        string avatarUrl "profile photo, /uploads/..."
    }
    SavedAddress {
        uuid id
        uuid userId
        string label "Home, Office..."
        string address
        string note "details for the technician"
        float latitude
        float longitude
        bool isDefault "one per customer; the picker starts here"
    }
    Technician {
        uuid id
        uuid userId
        string bio
        VerificationStatus verificationStatus "PENDING | APPROVED | REJECTED"
        string[] serviceAreas
        float basePrice
        float rating
        int totalReviews
        bool isAvailable "online / offline"
        float latitude
        float longitude
        bool isCertified "has an accepted certificate"
    }
    ServiceCategory {
        uuid id
        string name "unique"
        float basePrice "standard price, set by admins"
    }
    TechnicianService {
        uuid technicianId
        uuid categoryId
        float customPrice "unused since pricing rules"
    }
    TechnicianDocument {
        uuid technicianId
        DocumentType type "ID_CARD | SELFIE | TOOLS (required) | CERTIFICATE | PORTFOLIO (one each)"
        string url
        DocumentStatus status "PENDING | ACCEPTED | REUPLOAD"
        string note "why a new upload is needed"
    }
    PricingSettings {
        int id "always 1"
        float certifiedPct "15"
        float topRatedPct "10, from 4.8 stars and 20 reviews"
        float newTechPct "-10, under 5 finished jobs"
        float maxTotalPct "25"
    }
    SubscriptionPlan {
        uuid id
        string name "unique"
        float price "per period"
        PlanPeriod period "YEAR | MONTH"
        int visits "per period"
        int maxUnits
        string[] categoryIds "services covered"
        bool active "false = paused for sign-ups"
    }
    CustomerSubscription {
        uuid customerId
        uuid planId
        uuid technicianId "null until assigned or taken"
        SubscriptionStatus status "PENDING_PAYMENT | ACTIVE | EXPIRED | CANCELLED"
        float price "what was paid"
        json units "name + categoryId each"
        string address
        string orderId "Midtrans, PL-..."
        datetime endsAt
    }
    PlanVisit {
        uuid subscriptionId
        int number "visit 2 of 4"
        datetime scheduledAt
        PlanVisitStatus status "SCHEDULED | IN_PROGRESS | COMPLETED"
        float payout "technician share"
        string note "for the next visit"
        datetime proposedAt "new time the customer asked for, waiting for the technician"
    }
    Promotion {
        uuid technicianId
        string plan "WEEK | TWO_WEEKS | MONTH | BADGE"
        float price
        PaymentStatus status
        string orderId "Midtrans, PR-..."
        datetime startsAt
        datetime endsAt
    }
    RepairRequest {
        uuid id
        uuid customerId
        uuid categoryId
        string description
        string photoUrl
        float latitude
        float longitude
        string address "picked on the map"
        string addressNote "details for the technician"
        RequestStatus status
    }
    PasswordReset {
        uuid userId
        string codeHash "bcrypt of the 6-digit code"
        int attempts "max 5"
        datetime expiresAt "10 minutes"
        datetime verifiedAt
        datetime usedAt
    }
    Booking {
        uuid id
        uuid repairRequestId
        uuid customerId
        uuid technicianId
        datetime scheduledAt
        datetime proposedAt "technician's counter-offer"
        string proposedBy
        int proposalCount "times the technician proposed (max 3)"
        Role cancelledBy "CUSTOMER | TECHNICIAN | ADMIN, set when cancelled"
        string cancelReason "optional, from the customer"
        BookingStatus status
        float totalPrice
        PaymentStatus paymentStatus
        float servicePrice "the technician's price, before extras"
        float techLatitude "live location while ON_THE_WAY"
        float techLongitude
        string[] completionWork "finish-job report"
        string completionNote
    }
```

Things worth knowing:

- **A repair request can have several bookings.** Each booking is one attempt with one technician. If a technician declines or the customer cancels, the request reopens and the customer can book someone else, which creates a new booking. The app always looks at the **latest** booking (the API returns them newest first).
- **`User` and `Technician` are separate tables.** Login data lives on `User`; work data (price, location, verification) lives on `Technician`. Registering as a technician creates both rows; the `Technician` row starts `PENDING` and offline, with no location.
- **Reviews:** the customer can review a completed booking once (`Review.bookingId` is unique). Every new review recalculates the technician's `rating` (average) and `totalReviews` (count) from the `Review` table, so those two columns are a cache of the reviews, never typed in by hand.
- **All times are stored in UTC.** The app converts local time to UTC before sending (`Formatters.toIsoUtc`) and back when showing. 10:00 WIB is stored as 03:00 UTC.

---

## 5. The core flow: from broken appliance to finished job

```mermaid
sequenceDiagram
    actor C as Customer
    participant App as Android app
    participant API as API
    actor T as Technician

    C->>App: Describe problem (+ photo, location, category)
    App->>API: POST /upload (photo, optional)
    App->>API: POST /repair-requests
    Note over API: Request = PENDING
    App->>API: GET /repair-requests/:id/matches
    API-->>App: Up to 3 technicians (rating, distance, price)
    C->>App: Pick technician, choose date and time
    App->>API: POST /bookings
    Note over API: Booking = PENDING_ACCEPTANCE<br/>Request = MATCHED

    T->>App: Opens app (online)
    App->>API: GET /technician/bookings
    alt Accept
        App->>API: PATCH /bookings/:id/accept
        Note over API: Booking = SCHEDULED
    else Propose a new time (at most 3 times per booking)
        App->>API: PATCH /bookings/:id/propose-time
        Note over API: Booking = RESCHEDULE_PROPOSED
        C->>App: Accept or keep my time
        App->>API: PATCH /bookings/:id/accept-proposal (→ SCHEDULED)<br/>or /reject-proposal (→ PENDING_ACCEPTANCE)
    else Decline
        App->>API: PATCH /bookings/:id/decline
        Note over API: Booking = CANCELLED (cancelledBy TECHNICIAN)<br/>Request back to PENDING<br/>(customer can pick someone else)
    end

    T->>App: Taps I'm on the way
    App->>API: PATCH /bookings/:id/on-the-way (+ first location)
    Note over API: Booking = ON_THE_WAY
    loop every 15 s while T5 is open
        App->>API: PATCH /bookings/:id/location
    end
    C->>App: Watches the live map (polls every 10 s)
    App->>API: GET /bookings/:id/location
    T->>App: Taps I've arrived
    App->>API: PATCH /bookings/:id/start
    Note over API: Booking = IN_PROGRESS
    opt A part or extra work is needed
        T->>App: Add extra charge (item, amount, required or optional)
        App->>API: POST /bookings/:id/extra-charges
        C->>App: Approves or declines on the booking screen
        App->>API: PATCH /bookings/:id/extra-charges/:chargeId/approve or /decline
        Note over API: Approved: total = service + approved extras<br/>Declined and required: Booking = STOPPED, total = check fee
    end
    T->>App: Taps Mark complete (blocked while a charge waits for an answer)
    App->>API: PATCH /bookings/:id/complete
    Note over API: Booking = COMPLETED<br/>(counts toward earnings)

    C->>App: Taps Pay
    App->>API: POST /bookings/:id/pay
    API->>Midtrans: Snap transaction (order id, amount)
    Note over App: Opens the Midtrans page in a Custom Tab<br/>(QRIS, e-wallet, bank VA, card)
    Midtrans-->>API: POST /payments/midtrans/notification (when reachable)
    App->>API: POST /bookings/:id/pay/refresh (on return + every 5 s)
    API->>Midtrans: GET /v2/:orderId/status
    Note over API: settlement → Payment PAID, Booking.paymentStatus = PAID
    C->>App: Rates the job (1–5 stars, optional comment)
    App->>API: POST /bookings/:id/review
    Note over API: Review saved<br/>Technician rating = average of their reviews
```

### How matching works

`RepairRequestService.getMatches` (`services/api/src/services/repairRequest.service.ts`):

1. Find technicians who offer the request's category.
2. Keep only those who are `APPROVED`, `isAvailable` (online) and have a saved location, and drop anyone who already declined this request.
3. Compute the distance from the request's location with the Haversine formula (`src/utils/haversine.ts`).
4. Price each technician with the pricing rules (below): the category's standard price plus their adjustments. Each match carries `basePrice` (the result) and `pricing` (the breakdown).
5. Keep only technicians within the radius: `MATCH_RADIUS_KM` (10 km) by default, or `?radiusKm=` up to `WIDEN_RADIUS_KM` (25 km). Both are in `/config`.
6. Sort **saved technicians first** (the customer's hearts, `FavoriteTechnician`), then by **rating (highest first)**, then **promoted before not promoted** (a boost only breaks ties), then **distance (closest first)**, and return the **top 3**. Each match carries `isFavorite`, `isCertified`, `isPromoted` and the technician's `avatarUrl`.

When nothing is within 10 km, C4 shows "No technicians nearby right now" with **Widen to 25 km**, which asks again with `?radiusKm=25`.

### How the price is computed

Prices come from rules, not from the technician (`PricingService`, `src/services/pricing.service.ts`). Admins set a **standard price** per category (`ServiceCategory.basePrice`, AD6) and the **adjustments** (`PricingSettings`, AD9):

| Rule | Default | Applies when |
|---|---|---|
| Certified | +15% | the technician has an accepted certificate (`isCertified`) |
| Top rated | +10% | rating ≥ 4.8 with at least 20 reviews |
| New technician | −10% | fewer than 5 finished jobs |
| Maximum total | +25% | the sum of the adjustments is capped here |

The technician's price is `standard × (1 + total% / 100)`, rounded to the nearest Rp 1.000. Example: AC Rp 150.000, certified → Rp 172.500 → **Rp 173.000**. Changing a rule changes every price at once, including prices shown on T7, but not bookings already made (their `servicePrice` is stored).

`BookingService.create` uses the same service price the customer saw in the matches (`PricingService.priceForTechnician`). There is **no booking fee**: `totalPrice = servicePrice`. ServiceScout earns a **commission taken from the technician's share**: `COMMISSION_RATE` (12%) on jobs, approved extras and plan visits, `CHECK_COMMISSION_RATE` (8%) on a check fee. `servicePrice` is stored on the booking so later totals can be rebuilt from it. The booking is rejected if the technician isn't `APPROVED` or doesn't offer that category. In the app, customers see "Booking fee: Free" (`PriceBreakdown`); technicians and admins see the commission and what the technician keeps (`EarningsBreakdown`, both in `ui/customer/CustomerUi.kt`).

**Extra charges** (`ExtraCharge`). While a job is `IN_PROGRESS` the technician can add a part or extra work: `item`, `amount`, an optional `note`, and `required` (the job can't finish without it). One charge waits at a time, and the job can't be completed while it waits.

| Customer answer | Result |
|---|---|
| Approve | `totalPrice = servicePrice + approved extras`. Example: Rp 150.000 + Rp 85.000 → Rp 235.000 |
| Decline an optional charge | Nothing changes; the job goes on |
| Decline a required charge | Booking becomes `STOPPED` and `totalPrice = CHECK_FEE` = Rp 50.000. The technician then taps "Close as check visit" (`PATCH /bookings/:id/close-check`, a `CHECK_CLOSED` event) and the job leaves their active list |

**Technician earnings** (`technicianEarning` in `booking.service.ts`) are the total minus the commission: 88% for `COMPLETED` bookings (Rp 150.000 → Rp 132.000), 92% for `STOPPED` ones (Rp 50.000 → Rp 46.000), plus finished plan visits.

### Maintenance plans

`SubscriptionService` (`src/services/subscription.service.ts`):

1. **Subscribe** (`POST /subscriptions`): the customer sends the plan, units (up to `maxUnits`, each a service the plan covers), address, optional location and the first visit. The plan is saved as `PENDING_PAYMENT` with a Midtrans page (`PL-` order). One active plan per customer.
2. **Paid** (refresh or webhook): the plan becomes `ACTIVE` for a year (or a month), and its visits are laid out evenly from the first visit (4 a year = every ~3 months). Only a row still pending is updated, so it activates once.
3. **Technician**: the closest approved technician rated **4.7★ or higher** (`PLAN_MIN_RATING`) who offers one of the plan's services is assigned. With nobody eligible, the plan stays open and eligible technicians see it in T10 with "Take plan" (first come, first served).
4. **Visits**: the technician starts visits in order and finishes them with an optional note, which the next visit shows. Each visit pays `price / visits × 88%`, rounded to Rp 1.000 (Family Rp 1.290.000 / 4 → Rp 284.000).
5. **Expiry**: an `ACTIVE` plan past `endsAt` turns `EXPIRED` when read (no scheduled job).
6. **Reschedule** (My plan): the customer picks a new time for a visit that hasn't started. It must be at least a day ahead, before the plan ends, and between the visits before and after it. With a technician it waits as `proposedAt` until they accept (the visit moves) or decline (it stays); a new request replaces the old one, and starting the visit settles it. Without a technician it moves straight away.
7. **Chat**: the plan's customer and technician have their own conversation (`Message.subscriptionId`; a message belongs to a booking or a plan, never both). It's open while the plan is active and has a technician.
8. **History**: `PlanVisitEvent` records new-time requests and answers, starts and finishes, for notifications.

The checkout also shows what booking each visit would cost (standard prices × visits) and the plan discount against it.

---

## 6. Statuses

### Booking status (backend enum `BookingStatus`)

```mermaid
stateDiagram-v2
    [*] --> PENDING_ACCEPTANCE: customer books
    PENDING_ACCEPTANCE --> SCHEDULED: technician accepts
    PENDING_ACCEPTANCE --> RESCHEDULE_PROPOSED: technician proposes a time
    RESCHEDULE_PROPOSED --> SCHEDULED: customer accepts proposal
    RESCHEDULE_PROPOSED --> PENDING_ACCEPTANCE: customer keeps original time
    PENDING_ACCEPTANCE --> CANCELLED: technician declines\nor customer/admin cancels
    RESCHEDULE_PROPOSED --> CANCELLED: customer/admin cancels
    SCHEDULED --> CANCELLED: admin cancels
    SCHEDULED --> ON_THE_WAY: technician leaves
    SCHEDULED --> IN_PROGRESS: technician starts (already there)
    ON_THE_WAY --> IN_PROGRESS: technician arrives
    ON_THE_WAY --> CANCELLED: admin cancels
    IN_PROGRESS --> COMPLETED: technician completes
    IN_PROGRESS --> STOPPED: customer declines a required extra charge
    COMPLETED --> [*]
    CANCELLED --> [*]
```

Every transition is checked in `booking.service.ts`. For example, `accept` throws `BAD_REQUEST` unless the booking is `PENDING_ACCEPTANCE`, and every technician action checks that the booking belongs to that technician. A cancelled booking records who cancelled it in `cancelledBy` (`CUSTOMER`, `TECHNICIAN` or `ADMIN`), and every cancel reopens the request. A customer can add an optional `cancelReason` (C9 offers "Found another technician", "Changed my mind", "Time doesn’t work" and "Other").

**Time proposal limit.** A technician can propose a new time at most `MAX_TIME_PROPOSALS` (3) times per booking, so the back-and-forth ends. `proposalCount` goes up on every proposal, whether the customer accepts it or keeps their time. The 4th proposal is rejected with `BAD_REQUEST`. After that the technician can only accept or decline. The app shows "Proposal n/3" on the customer's proposal card and disables Propose time on T1/T2 once the limit is reached. The same constant lives in the app (`data/model/Models.kt`).

### Repair request status (backend enum `RequestStatus`)

| Status | When |
|---|---|
| `PENDING` | Just created, or reopened after a technician declined or the customer cancelled the booking. Bookable and cancellable. |
| `MATCHED` | A booking was created for it and waits for the technician (including a proposed new time). |
| `ACCEPTED` | The technician accepted, or the customer took the technician's proposed time. Stays through on the way and the job. |
| `COMPLETED` | The job was completed, or a stopped job was closed as a check visit. |
| `CANCELLED` | The customer cancelled it while it was `PENDING`. |

A decline or cancel of the booking reopens the request as `PENDING`. Requests from before this change were backfilled by the migration `20261026090100_close_finished_requests`.

### What the user actually sees (`DisplayStatus`)

Users never see raw enums. `ui/components/Status.kt` combines the request status and its latest booking into one label:

| Shown as | Derived from |
|---|---|
| Choose a technician | Request has no booking yet |
| Awaiting confirmation | Latest booking `PENDING_ACCEPTANCE` |
| New time proposed | Latest booking `RESCHEDULE_PROPOSED` |
| Scheduled | Latest booking `SCHEDULED` |
| On the way | Latest booking `ON_THE_WAY` |
| In progress | Latest booking `IN_PROGRESS` |
| Job stopped | Latest booking `STOPPED` (a required extra charge was declined) |
| Completed | Latest booking `COMPLETED` |
| Declined by technician | Latest booking `CANCELLED` with `cancelledBy = TECHNICIAN` |
| Booking cancelled | Latest booking `CANCELLED` with `cancelledBy = CUSTOMER` or `ADMIN` |
| Request cancelled | Request `CANCELLED` |

There is no `DECLINED` value in the database; `cancelledBy` tells the two kinds of cancel apart. Bookings cancelled before that column existed have it empty, and fall back to the old rule: request back to `PENDING` = declined, request still `MATCHED` = cancelled by the customer.

While a request is open again (`PENDING`), C9 shows **Find another technician** and **Cancel request**, and the request stays in the Active tab of My requests.

---

**Status history.** Every status change adds a `BookingEvent` (`BOOKED`, `ACCEPTED`, `DECLINED`, `TIME_PROPOSED`, `PROPOSAL_ACCEPTED`, `PROPOSAL_REJECTED`, `ON_THE_WAY`, `STARTED`, `COMPLETED`, `CANCELLED`). C9's timeline shows when each step happened. Bookings made before the history existed start with a `BOOKED` event dated when they were created.

**Suspended accounts.** An admin can suspend a customer or technician for a set time (1 minute up to 5 years) or indefinitely. While suspended, `POST /auth/login` and every authenticated request answer `403 ACCOUNT_SUSPENDED`, so an open session is cut off right away. A timed suspension ends by itself once `suspendedUntil` passes, so no scheduled job is needed (`src/utils/suspension.ts`). The login screen shows the end date in the phone's time zone.

## 7. Backend (services/api)

### Request lifecycle

A request passes through these layers, each in its own folder under `src/`:

```
routes/        URL → middleware chain → controller
middleware/    authMiddleware (reads the JWT), roleMiddleware (checks role), errorHandler
validators/    Zod schemas for request bodies (bad input → 400 VALIDATION_ERROR)
controllers/   Read req, call a service, send JSON
services/      Business rules and Prisma queries
utils/         jwt, password hashing (bcrypt), haversine
```

- **Auth:** `POST /auth/login` returns a JWT (valid 7 days) signed with `JWT_SECRET`. Send it as `Authorization: Bearer <token>`. `authMiddleware` loads the user and puts it on `req.user`.
- **Errors:** Services throw plain objects like `{ code: 'NOT_FOUND', message }`. `errorHandler` turns them into HTTP status codes with the body `{ "error": { "code", "message" } }`.

| Code | HTTP |
|---|---|
| `VALIDATION_ERROR` (Zod) | 400 |
| `BAD_REQUEST` | 400 |
| `INVALID_CREDENTIALS`, `UNAUTHORIZED` | 401 |
| `FORBIDDEN` | 403 |
| `ACCOUNT_SUSPENDED` (also sends `suspendedUntil` and `indefinite`) | 403 |
| `NOT_FOUND` | 404 |
| `EMAIL_TAKEN`, `PHONE_TAKEN`, `CONFLICT` | 409 |
| anything else | 500 |

### Endpoints

| Method | Path | Who | What |
|---|---|---|---|
| GET | `/health` | anyone | API and DB status |
| GET | `/config` | anyone | Business rules the app shows: `commissionRate`, `checkCommissionRate`, `checkFee`, `maxTimeProposals`, `planMinRating`, plus `defaultLocation` (where the map starts without GPS) and `support` (Help screen contacts, null when not set). The app loads them on start (`RemoteConfig`) and keeps its own defaults only for when the API can't be reached |
| GET | `/notifications` | customer or technician | The last 60 days of what the other side did on your bookings (`BookingEvent`) and plan visits (`PlanVisitEvent`), newest first, max 50: `{ type, actorRole, createdAt, bookingId, requestId, categoryName, name }`; plan updates have `PLAN_` types with `visitId`, `subscriptionId`, `visitNumber` and `visitsTotal` instead of the booking ids. Customers see the technician's and admin's actions, technicians the customer's (new requests, answers, payments, new visit times) |
| POST | `/devices` | logged in | Registers this phone for push: `{ token }` (the Firebase token). A phone belongs to the last account that logged in on it |
| DELETE | `/devices/:token` | the phone's owner | Stops push on this phone (logout) |
| POST | `/repair-requests/:id/watch` | the request's customer | C4 "Notify me": one push when an approved, online technician who offers the service is within 25 km. Only while the request is `PENDING` |
| POST | `/auth/register` | anyone | Create a CUSTOMER or TECHNICIAN account (technicians also get a `PENDING` profile) |
| POST | `/auth/login` | anyone | Email or phone + password → token |
| GET | `/auth/me` | logged in | Current user, including phone (the app uses this to pick the home screen) |
| PATCH | `/auth/me` | logged in | Update `name` (min 2), `phone` (min 8, unique → 409) and `avatarUrl` (a `/uploads/...` path from `/upload`, or null to remove; outside URLs are refused). Email can't be changed |
| PATCH | `/auth/password` | logged in | `currentPassword` + `newPassword` (min 6). Wrong current password → 400 |
| POST | `/auth/forgot-password` | anyone | `email` → a 6-digit code by email (`MailService`); without email setup it's printed in the server log instead. Same answer whether or not the email exists: `{ sentTo (masked), expiresInMinutes, resendInSeconds, byEmail }` (`byEmail` depends only on the server's setup). 429 within a minute of the last code |
| POST | `/auth/verify-reset-code` | anyone | `email` + `code` → `{ resetToken }` (15 minutes). Wrong code → 400; after 5 wrong tries the code stops working |
| POST | `/auth/reset-password` | anyone | `resetToken` + `newPassword` (min 6). Works once; the token can't be used to log in |
| GET | `/geo/search` | logged in | `q` (3+ characters), optional `lat`/`lng` to prefer nearby places → `[{ name, area, latitude, longitude }]` (Nominatim, Indonesia only) |
| GET | `/geo/reverse` | logged in | `lat`, `lng` → the address under the map pin |
| GET | `/categories` | anyone | Service categories with base prices |
| POST | `/upload` | logged in | Upload one photo (field `photo`, JPG/PNG, max 5 MB) → `{ url }` |
| POST | `/repair-requests` | customer | Create a request: `categoryId`, `description`, optional `photoUrl`, `latitude`, `longitude`, optional `address` and `addressNote` (max 200 each) |
| GET | `/repair-requests` | customer | Own requests, each with its bookings (newest first) |
| GET | `/repair-requests/:id` | owner | One request with bookings |
| PATCH | `/repair-requests/:id/cancel` | customer | Cancel a `PENDING` request |
| GET | `/repair-requests/:id/matches` | customer | Top 3 matched technicians within 10 km; `?radiusKm=` widens it (25 km at most) |
| POST | `/bookings` | customer | Book a technician (`scheduledAt` must be in the future) |
| GET | `/bookings` | customer | Own bookings |
| GET | `/bookings/:id` | logged in | One booking |
| PATCH | `/bookings/:id/cancel` | customer | Cancel while `PENDING_ACCEPTANCE` or `RESCHEDULE_PROPOSED`, with an optional `reason` (max 200). Reopens the request |
| PATCH | `/bookings/:id/accept-proposal` | customer | Take the technician's proposed time |
| PATCH | `/bookings/:id/reject-proposal` | customer | Keep the original time |
| POST | `/bookings/:id/pay` | customer | Once the booking is `COMPLETED` or `STOPPED`: creates a Midtrans Snap transaction for the current total and returns `{ orderId, redirectUrl, sandbox }`. A page that is still open is reused. 409 if already paid, 503 if the Midtrans keys are missing |
| POST | `/bookings/:id/pay/refresh` | customer or technician of the booking | Asks Midtrans for the transaction status, saves it (PAID, still PENDING, or FAILED), and returns the booking |
| POST | `/payments/midtrans/notification` | Midtrans (no login) | HTTP notification. The SHA-512 signature is checked, then the status is read back from Midtrans before anything is saved. `PR-` orders are boosts, `PL-` orders are maintenance plans, the rest are bookings |
| PATCH | `/bookings/:id/extra-charges/:chargeId/approve` | customer | Approve a waiting extra charge; the total is rebuilt |
| PATCH | `/bookings/:id/extra-charges/:chargeId/decline` | customer | Decline it. A required one stops the job at the check fee |
| POST | `/bookings/:id/review` | customer | Review a `COMPLETED` booking once: `rating` 1–5, optional `comment` (max 500). Updates the technician's rating |
| PATCH | `/bookings/:id/accept` | technician | Accept |
| PATCH | `/bookings/:id/decline` | technician | Decline (reopens the request) |
| PATCH | `/bookings/:id/propose-time` | technician | Propose `proposedAt`. At most 3 times per booking |
| PATCH | `/bookings/:id/on-the-way` | technician | `SCHEDULED` → `ON_THE_WAY`, with an optional first `latitude`/`longitude` |
| PATCH | `/bookings/:id/location` | technician | Live location while `ON_THE_WAY` (`latitude`, `longitude`) |
| GET | `/bookings/:id/location` | customer or technician of the booking | Status and the technician's last position |
| GET | `/bookings/:id/messages` | customer or technician of the booking | Chat (the plan chat works the same at `/subscriptions/:id/messages`), oldest first (`?after=<ISO time>` for polling). Each message has `mine`; `canSend` is false once the job is over |
| POST | `/bookings/:id/messages` | customer or technician of the booking | Send `content` (1–1000 chars) while the booking is `SCHEDULED`, `ON_THE_WAY` or `IN_PROGRESS` |
| PATCH | `/bookings/:id/start` | technician | Start a `SCHEDULED` or `ON_THE_WAY` job. Clears the live location |
| POST | `/bookings/:id/extra-charges` | technician | Add a part or extra work while `IN_PROGRESS`: `item` (2–80), `amount` (Rp 1.000–10.000.000), `required`, optional `note` (max 200). One may wait at a time |
| PATCH | `/bookings/:id/close-check` | technician | Close a `STOPPED` job as a check visit |
| PATCH | `/bookings/:id/complete` | technician | Complete an `IN_PROGRESS` job (not while an extra charge waits) with an optional report: `work` (up to 10 items), `note` (max 500), `photos` (up to 6, `{ url, label: BEFORE \| AFTER }`) |
| GET | `/technicians/:id` | logged in | Public profile of an approved technician (name only, no email or phone), with `isFavorite` for the viewer, `isCertified` and `isPromoted` |
| GET | `/technicians/:id/reviews` | logged in | Reviews, newest first (`?page=1&limit=10`) |
| GET | `/plans` | logged in | Plans open for sign-up, yearly first, with the services they cover |
| GET | `/subscriptions/me` | customer | `{ subscription }`: the active plan (or one waiting for payment) with plan, technician and visits, or null |
| POST | `/subscriptions` | customer | Start a plan: `planId`, `units` [{ name, categoryId }], `address`, optional `latitude`/`longitude`, `firstVisitAt` (future). Returns the Midtrans page. 409 with an active plan |
| POST | `/subscriptions/:id/refresh` | customer | Ask Midtrans about the plan payment and return the plan |
| POST | `/subscriptions/:id/renew` | the plan's customer | Renew: in the last 30 days of a plan or up to 30 days after it ended. Opens a Midtrans page at today's plan price (`PL-R-` order); once paid, another period and its visits are added after the current end. `GET /subscriptions/me` returns `renewal { canRenew, price, visits, pending, renewedTimes }` and still shows a plan for 30 days after it ended |
| PATCH | `/subscriptions/visits/:visitId/reschedule` | customer | `{ scheduledAt }`: move a visit, or ask the technician to (rules under Maintenance plans). Returns `{ subscription }` |
| GET | `/subscriptions/:id/messages` | the plan's customer or technician | Plan chat, same shape and polling as the booking chat; `canSend` while the plan is active with a technician |
| POST | `/subscriptions/:id/messages` | the plan's customer or technician | Send `content` (1–1000 chars) |
| GET | `/favorites` | customer | Saved technicians, newest first, with `completedWithYou` (finished jobs for this customer) |
| PUT | `/favorites/:technicianId` | customer | Save an approved technician (saving twice is fine) |
| DELETE | `/favorites/:technicianId` | customer | Remove a saved technician |
| GET | `/addresses` | customer | Saved addresses, default first |
| POST | `/addresses` | customer | Add `{ label, address, note?, latitude, longitude, isDefault? }` (at most 10; the first one becomes the default) |
| PATCH | `/addresses/:id` | customer | Rename, move the pin (both coordinates together) or make it the default |
| DELETE | `/addresses/:id` | customer | Delete; deleting the default hands it to the oldest address left |
| GET | `/technician/profile` | technician | Own profile with services, `documents`, `isPromoted` / `promotedUntil`, and `pricing` (the adjustments that apply and each service's standard and own price) |
| PATCH | `/technician/profile` | technician | Update bio, service areas, categories, and work location (`latitude` + `longitude`, sent together). Prices aren't set here |
| GET | `/technician/plan-visits` | technician | `eligible` (approved and rated 4.7+), each plan's next visit, and plans still looking for a technician |
| GET | `/technician/plan-visits/:id` | technician | Visit detail: customer, address, distance, units checklist, last visit's note |
| PATCH | `/technician/plan-visits/:id/start` | technician | Start a scheduled visit (earlier visits must be finished) |
| PATCH | `/technician/plan-visits/:id/complete` | technician | Finish it with an optional `note` (max 300) for the next visit |
| PATCH | `/technician/plan-visits/:id/reschedule/accept` (or `/decline`) | technician | Answer the customer's new time: accept moves the visit, decline keeps it |
| POST | `/technician/plans/:subscriptionId/take` | technician (4.7+) | Take an open plan; 409 if someone else was first |
| GET | `/technician/documents` | technician | Own documents (ID card, selfie, tools & workspace, certificate, portfolio) with status and the admin's note |
| PUT | `/technician/documents/:type` | technician | Upload or replace `ID_CARD`, `SELFIE`, `TOOLS`, `CERTIFICATE` or `PORTFOLIO` (`url` from `/upload`). It goes back to review; a new certificate removes Certified until it is accepted |
| POST | `/technician/documents/submit` | technician | T8 "Submit for review": needs `ID_CARD`, `SELFIE` and `TOOLS` uploaded and none sent back. Saves `documentsSubmittedAt` |
| DELETE | `/technician/documents/PORTFOLIO/photos?url=` | technician | Remove one portfolio photo (a portfolio keeps up to 6; each `PUT .../PORTFOLIO` adds one) |
| GET | `/technician/promotions` | technician | Promoted plans (`WEEK` 7 days Rp 25.000, `TWO_WEEKS` 14 days Rp 50.000, `MONTH` 30 days Rp 100.000), `badge` (Verified badge Rp 49.000 a year: `endsAt` of the running one, `canBuy` = approved and certified), the boost running now, a payment page still open, and `canBuy` (approved technicians only) |
| POST | `/technician/promotions` | technician | Start a boost or the badge: `plan` (`WEEK`, `TWO_WEEKS`, `MONTH` or `BADGE`). Returns the Midtrans page `{ promotionId, orderId, redirectUrl, sandbox }`; an open page for the same plan is reused |
| POST | `/technician/promotions/:id/refresh` | technician | Ask Midtrans about the boost payment and return the overview. A paid boost starts now, or when the running one ends |
| PATCH | `/technician/availability` | technician | Go online/offline |
| GET | `/technician/bookings` | technician | All own bookings |
| GET | `/technician/bookings/:id` | technician | One own booking |
| GET | `/technician/earnings` | technician | Totals for all time and this month (after ServiceScout's commission), plus completed jobs and check visits (`earned`, `checkVisit`, the customer's rating if any) |
| GET | `/admin/technicians` | admin | All technicians with services, prices (from the rules), location flag, jobs done, documents, `isCertified` and `promotedUntil` |
| PATCH | `/admin/technicians/:id/verification` | admin | Set `PENDING`, `APPROVED` or `REJECTED` (anything but approved also forces offline) |
| GET | `/admin/bookings` | admin | All bookings, newest scheduled first |
| PATCH | `/admin/bookings/:id/cancel` | admin | Cancel a `PENDING_ACCEPTANCE`, `RESCHEDULE_PROPOSED`, `SCHEDULED` or `ON_THE_WAY` booking (reopens the request) |
| GET | `/admin/categories` | admin | Categories with the number of approved technicians offering each |
| POST | `/admin/categories` | admin | Create a category (names are unique, case-insensitive → 409) |
| PATCH | `/admin/categories/:id` | admin | Edit name, description, standard price |
| PATCH | `/admin/documents/:id` | admin | `status` `ACCEPTED` or `REUPLOAD` (with a `note`, max 200). Accepting a certificate makes the technician Certified |
| GET | `/admin/plans` | admin | All plans with active subscribers, plus `activeSubscribers` and `revenue` (all plans paid) |
| POST | `/admin/plans` | admin | Create a plan: `name`, `price`, `period` (YEAR / MONTH), `visits`, `maxUnits`, `categoryIds`, optional `active`. Names are unique → 409 |
| PATCH | `/admin/plans/:id` | admin | Edit a plan or pause sign-ups (`active: false`). Existing subscribers keep what they paid |
| GET | `/admin/pricing` | admin | The pricing rules |
| PATCH | `/admin/pricing` | admin | Change any of `certifiedPct`, `topRatedPct`, `topRatedMinRating`, `topRatedMinReviews`, `newTechPct`, `newTechMaxJobs`, `maxTotalPct` |
| GET | `/admin/platform` | admin | Counts of customers, approved technicians and categories, plus money paid through Midtrans: `gmv` (paid jobs + plans), `revenue` = `revenueCommission` (12% of paid jobs, 8% of paid check fees) + `revenueBoosts` + `revenuePlans` (plan prices minus visit pay), and `paidJobs` |
| GET | `/admin/users` | admin | All customers and technicians, with suspension state, booking/job count and (technicians) verification, rating and area |
| GET | `/admin/users/:id` | admin | One user plus stats (customers: total spent, reviews written) and the latest 3 bookings |
| PATCH | `/admin/users/:id/suspend` | admin | `durationMinutes` (1 minute to 5 years) or `indefinite: true`, optional `reason`. A suspended technician goes offline. Admins can't be suspended |
| PATCH | `/admin/users/:id/lift-suspension` | admin | End a suspension early |
| POST | `/admin/users/:id/send-password-reset` | admin | Email a customer or technician a reset code (the same flow and 1-minute limit as Forgot password; 404 for admins) |

Mind the two prefixes: `/technicians/...` (plural) is the public, customer-facing profile; `/technician/...` (singular) is the logged-in technician's own dashboard.

### Environment variables (`services/api/.env`)

| Variable | Example | Notes |
|---|---|---|
| `DATABASE_URL` | `postgresql://postgres:postgres@localhost:5432/servicescout` | Matches `docker-compose.yml` |
| `JWT_SECRET` | any long random string | Falls back to `fallback-secret` if missing. Always set it. |
| `PORT` | `4000` | The app expects 4000 |
| `MIDTRANS_SERVER_KEY` | `SB-Mid-server-…` | From the Midtrans dashboard (Settings → Access Keys). Without it, Pay answers 503. Never commit it |
| `MIDTRANS_CLIENT_KEY` | `SB-Mid-client-…` | Not used by the server yet; kept with the server key for a future in-app Snap |
| `MIDTRANS_FINISH_URL` | `servicescout://payment/finish` | Optional. Where the Snap page sends the customer when done; the default deep link reopens the app (`MainActivity` is `singleTask` with a `servicescout://payment` intent filter) |
| `NOMINATIM_USER_AGENT` | `ServiceScout/1.0 (...)` | Identifies the app to OpenStreetMap's Nominatim (required by its usage policy). `NOMINATIM_URL` points to another Nominatim server if needed |
| `SUPPORT_WHATSAPP`, `SUPPORT_EMAIL` | empty | Contacts on the app's Help screen (WhatsApp in international format, e.g. `6281234567890`). Empty hides that button |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_SECURE`, `SMTP_USER`, `SMTP_PASS`, `MAIL_FROM` | empty, 587, false | Mail server for reset codes (Gmail with an App Password, Brevo, Mailtrap...). Wins over Ethereal |
| `MAIL_ETHEREAL` | empty | `true` sends to Ethereal, a test inbox that never delivers; each email's preview link is logged. Some networks block it (the dev laptop's does); Mailtrap's sandbox is the alternative. `npm run mail:test -- you@example.com` checks the setup |
| `MIDTRANS_IS_PRODUCTION` | `false` | `true` switches to production URLs and real money (needs an approved merchant account) |

---

## 8. Android app (apps/android)

### Stack

Kotlin, Jetpack Compose (Material 3), Hilt for dependency injection, Retrofit + kotlinx.serialization for the API, DataStore for the token, Coil for images, Play Services Location for GPS, osmdroid for the OpenStreetMap live map (free, no API key). `minSdk 24`, `targetSdk 34`. Because of `minSdk 24`, the code uses `java.text`/`Calendar` instead of `java.time`.

### Architecture

The app follows MVVM with one-way data flow:

```
Screen (Composable)  ── user events ──▶  ViewModel  ──▶  Repository  ──▶  Retrofit API
        ▲                                   │
        └──────── StateFlow<UiState> ───────┘
```

- **Screens** only draw state and forward events. They get their ViewModel with `hiltViewModel()`.
- **ViewModels** hold a `MutableStateFlow` of a state data class (`isLoading`, data, `error`), call repositories inside `viewModelScope.launch`, and catch errors into the state.
- **Repositories** are thin wrappers over the Retrofit interfaces (`data/repository`). `AuthRepository` also saves and clears the token.
- **`AuthInterceptor`** reads the token from DataStore and adds the `Authorization` header to every request.

### Package map (`java/com/servicescout/app/`)

| Package | Contents |
|---|---|
| `MainActivity.kt`, `ServiceScoutApp.kt` | Entry point (edge-to-edge, status bar scrim) and the Hilt application class |
| `data/model/Models.kt` | All API data classes (`RepairRequest`, `Booking`, `TechnicianMatch`, `TechnicianBooking`, `EarningsSummary`…) |
| `data/remote/` | Retrofit interfaces (`AuthApi`, `AdminApi`, `CustomerApi.kt` holds the rest) and `AuthInterceptor` |
| `data/repository/` | `AuthRepository`, `AppearanceRepository` (Light / Dark / System, kept on the phone), `CustomerRepository`, `TechnicianRepository`, `AdminRepository` (interface), `ApiAdminRepository` (real API) and `FakeAdminRepository` (sample data for previews and offline demos) |
| `di/` | `NetworkModule` (Retrofit, OkHttp, DataStore, base URL) and `AdminModule` (binds `ApiAdminRepository`; swap in the fake one to demo without a backend) |
| `ui/theme/` | Design tokens: `Color.kt` (`AppColors` over a `LightPalette` / `DarkPalette`), `Type.kt` (`AppType`), `Shape.kt` (`AppShapes`, `AppSpacing`, shadows), `Theme.kt` |
| `ui/components/` | Reusable UI: buttons, inputs, chips, spheres, cards, bottom nav, sheets, empty/error/loading states, `Status.kt` |
| `ui/util/` | `Formatters` (Rupiah, dates, UTC conversion), `Geo` (client-side distance), `Motion` (durations, easing, reduced motion) |
| `ui/navigation/` | `NavGraph.kt` (all routes) and `Transitions.kt` (screen animations) |
| `ui/auth/` | Splash, onboarding, login, register + `AuthViewModel` |
| `ui/customer/` | Customer screens, `CustomerShell` (tabs + "+" button), view models |
| `ui/technician/` | Technician screens, `TechnicianShell` (tabs + Online/Offline button), view models |
| `ui/admin/` | Admin screens, `AdminShell` (tabs + "Review next" button), `AdminViewModel` |
| `ui/settings/` | `Appearance.kt`: the Appearance row and sheet shared by the customer Profile, technician Profile and admin More |

### App start and navigation

```mermaid
flowchart TD
    S["splash"] -->|onboarding not done yet| O["onboarding"]
    S -->|no token| L["login"]
    O --> L
    L <--> R["register"]
    S -->|token valid → GET /auth/me| Role{role}
    L --> Role
    R --> Role
    Role -->|CUSTOMER| CH["customer_home"]
    Role -->|TECHNICIAN| TH["tech_home"]
    Role -->|ADMIN| AH["admin_home"]
```

The splash screen waits at least 1.2 s. Onboarding shows once per install (a flag in DataStore). After that, if a token is saved, the app calls `/auth/me` and opens the home for that role. If the call fails (expired token, server down), the token is cleared and the user goes to login.

Each role has a **shell**: a bottom nav with four tabs and a center button. Switching tabs replaces the screen (fade); opening a detail screen slides in from the right; creation flows slide up like a sheet.

| Role | Tabs | Center button |
|---|---|---|
| Customer | Home · Requests · Notifications · Profile | **+** opens a new repair request |
| Technician | Home · Jobs · Earnings · Profile | **Online/Offline** toggle (asks before going offline) |
| Admin | Dashboard · Technicians · Bookings · More | **Review next** opens the next pending technician (badge = count) |

### Screen index

Screen IDs match the Figma frames in `docs/design/frames`.

| ID | Screen | File (`ui/...`) | Route |
|---|---|---|---|
| A1–A4 | Splash, onboarding, login (with "Forgot password?"), register | `auth/*Screen.kt` | `splash`, `onboarding`, `login`, `register` |
| A5 | Forgot password: email, 6-digit code, new password, back to login with a toast | `auth/ForgotPasswordScreen.kt` | `forgot_password?email=` |
| C1 | Customer home | `customer/CustomerHomeScreen.kt` | `customer_home` |
| C2 | New repair request, and Pick location (map + search, full-screen over C2; without GPS it starts at the customer's latest request, else `defaultLocation` from `/config`) | `customer/RepairRequestScreen.kt`, `location/LocationPicker.kt` (also used for saved addresses and the technician's work location) | `repair_request_new`, `repair_request/{categoryJson}` |
| C3–C4 | Finding technicians / matches, with Filter & sort (on the phone, `MatchFilters.kt`); when nothing is within 10 km, "No technicians nearby" with Widen to 25 km | `customer/MatchingScreen.kt` | `matching/{requestId}` |
| C5–C6 | Technician detail + booking sheet, save heart | `customer/TechnicianDetailScreen.kt` | `technician_detail/{requestId}/{matchJson}` (`requestId` = `none` when opened from Saved technicians: no distance, no booking) |
| C7 | Request sent | `customer/BookingConfirmationScreen.kt` | `booking_confirmation` |
| C8 | My requests | `customer/BookingHistoryScreen.kt` | `booking_history` |
| C9 | Request detail | `customer/RepairRequestDetailScreen.kt` | `repair_request_detail/{requestId}` |
| C10–C11 | Notifications (booking updates, new ones marked), profile | `customer/CustomerAccountScreens.kt`, `notifications/Notifications.kt` | `customer_notifications`, `customer_profile` |
| T1 bell | Technician notifications (new requests, answers, payments) | `notifications/Notifications.kt` | `tech_notifications` |
| C11 | Edit profile (change photo, name, phone, change password, saved addresses) | `customer/EditProfileScreen.kt`, `profile/ProfilePhoto.kt` | `customer_edit_profile` |
| C11 | Saved addresses (add and edit on the map, make default, delete) | `customer/SavedAddressesScreen.kt` | `saved_addresses` |
| C13 / T5 chat | Booking chat, shared by both roles | `chat/ChatScreen.kt` | `chat/{bookingId}?name=` |
| C14 | Pay sheet and "Finish paying" card (on C9), Midtrans page in a Custom Tab, Success incl. check fee | `customer/PaymentScreens.kt` | `payment_success/{requestId}` |
| C15 | Maintenance plans / My plan (active, with Reschedule and Chat on the next visit), Plan checkout, Subscribed | `customer/MaintenancePlanScreens.kt` | `maintenance_plans`, `plan_checkout/{planId}`, `plan_subscribed` |
| C16 | Saved technicians | `customer/SavedTechniciansScreen.kt` | `saved_technicians` |
| T1 | Technician home | `technician/TechnicianHomeScreen.kt` | `tech_home` |
| T2 | Request detail | `technician/RequestDetailScreen.kt` | `tech_request_detail/{id}` |
| T3 | All new requests | `technician/RequestListScreen.kt` | `tech_request_list` |
| T4 | Jobs (Scheduled, In progress, Plans) | `technician/ActiveJobsScreen.kt` | `tech_jobs` |
| T10 | Plans tab and Plan visit detail (chat with the customer, accept or decline a new time) | `technician/PlanVisitScreens.kt` | `tech_plan_visit/{id}` |
| T5 | Job detail | `technician/JobDetailScreen.kt` | `tech_job_detail/{id}` |
| T6 | Earnings | `technician/EarningsScreen.kt` | `tech_earnings` |
| T7 | Profile, with "Grow your business" and "Your prices"; tap the avatar to change the photo, Work location "Update" opens the map picker | `technician/TechnicianProfileScreen.kt` | `tech_profile` |
| Help | Common questions for the role (numbers from `/config`) and the support contacts; opened from both profiles | `help/HelpScreen.kt` | `help/{customer or technician}` |
| T8 | Verification documents | `technician/VerificationDocumentsScreen.kt` | `tech_documents` |
| T9 | Boost your profile, Pay for promotion (Midtrans), Promotion active | `technician/BoostScreen.kt` | `tech_boost` |
| AD1 | Admin dashboard (today, verification queue, revenue and GMV, platform counts) | `admin/AdminHomeScreen.kt` | `admin_home` |
| AD2 | Technicians | `admin/AdminTechniciansScreen.kt` | `admin_technicians` |
| AD3 | Technician review, documents with preview (accept / ask to re-upload) | `admin/AdminTechnicianReviewScreen.kt` | `admin_technician/{id}` |
| AD4 | Bookings | `admin/AdminBookingsScreen.kt` | `admin_bookings` |
| AD5 | Booking detail | `admin/AdminBookingDetailScreen.kt` | `admin_booking/{id}` |
| AD6 | Categories | `admin/AdminCategoriesScreen.kt` | `admin_categories` |
| AD7 | Users, user detail (Send password reset email), suspend sheet | `admin/AdminUsersScreen.kt` | `admin_users`, `admin_user/{id}` |
| AD8 | More | `admin/AdminMoreScreen.kt` | `admin_more` |
| AD9 | Pricing rules + edit sheets | `admin/AdminPricingScreen.kt` | `admin_pricing` |
| AD10 | Subscription plans + add / edit sheet | `admin/AdminPlansScreen.kt` | `admin_plans` |

`booking/{requestId}/{matchJson}` (`BookingScreen.kt`) is the older full-screen booking form, kept as a fallback route. The current flow books from the sheet on C5.

### Conventions

- **All user-facing text lives in `res/values/strings.xml`.** No hardcoded strings in Kotlin. The UI language is English.
- **Counts use `<plurals>`** with `pluralStringResource` ("1 job", "2 jobs"), never a string with "%d jobs". Relative times come from `relativeAgo()` (`ui/util/RelativeTime.kt`); `Formatters.ago()` only works out the hours or days, so it stays testable.
- **Errors shown to users go through `userMessage(e)`** (`ui/util/ErrorText.kt`): the API's own message, "can't reach ServiceScout" for network problems, or a generic error, all from `strings.xml` via `AppText` (set up in `ServiceScoutApp`). Never put `e.message` in UI state: it reads like "Failed to connect to /10.0.2.2:4000".
- **Business numbers come from the API.** Use `COMMISSION_RATE`, `CHECK_COMMISSION_RATE`, `CHECK_FEE`, `MAX_TIME_PROPOSALS`, `technicianEarning()` and `commissionPercentText` / `planMinRatingText` (backed by `RemoteConfig`), never a literal 12% or Rp 50.000.
- **Colors, type and spacing come from `AppColors`, `AppType`, `AppShapes` and `AppSpacing`.** Don't write `Color(0xFF…)` in screens. Read tokens when drawing, not once at startup: an `enum` or top-level `val` that stores `AppColors.X` keeps the light color in dark mode (see `DisplayStatus`, which looks its color up on use).
- **Times:** pickers produce local time; convert with `Formatters.toIsoUtc` before sending. Parse API times with `Formatters.parseIso`.
- **Navigation arguments** that are objects (a category, a match) are passed as URL-encoded JSON strings, e.g. `technician_detail/{requestId}/{matchJson}`.
- **Every list screen** has loading (skeleton), empty and error states from `ui/components/States.kt`.
- Most screens have `@Preview`s using `PreviewData`, so you can check layouts in Android Studio without running the backend.

---

## 9. Design system

The visual rules come from `DESIGN.md` (in the project root folder) and the Figma file. In code:

- **Fonts:** Instrument Sans (UI text) and Newsreader SemiBold (serif headlines and names), bundled in `res/font`.
- **Color:** A warm off-white canvas, deep teal primary (`#0E5E63`), and four "material" families used for spheres and accents: Ice (blue), Mint (green), Heat (amber) and Ember (red). Dynamic color is off.
- **Light and dark:** Profile → Appearance picks Light, Dark or System default. `ServiceScoutTheme` swaps the palette behind `AppColors`, so screens need no changes. In dark mode surfaces turn dark teal-grey, Primary becomes a light teal with dark text on it, and HeroInk flips (dark chips become light chips). Text on light spheres uses the fixed `SphereInk`, not HeroInk.
- **Signature elements:** glossy *spheres* for categories, avatars and stats; *floating cards* with soft shadows; *stacked cards* for lists; a *hero ring* that shows booking progress in 5 steps.
- **Motion** (`ui/util/Motion.kt`, `ui/navigation/Transitions.kt`): details slide in at 350 ms, sheets slide up at 400 ms, tabs fade at 150 ms. Loaders and count-up numbers stop animating when the system's reduced-motion setting is on.
- **Launcher icon:** a simplified beaver head drawn by `docs/design/brand/launcher_mark.py`. Edit the script and re-run it to change the icon in every density.

---

## 10. Running and testing locally

The short version (full commands in the [README](../README.md), step by step with troubleshooting in the [run tutorial](TUTORIAL_RUN.md)):

1. Start Docker Desktop, then `docker compose up -d` in the repo root to run PostgreSQL.
2. In `services/api`: copy `.env.example` to `.env` and fill it in, `npm install`, `npx prisma migrate deploy`, `npm run prisma:seed`, `npm run seed:demo`, `npm run dev`. Check `http://localhost:4000/health`.
3. Open `apps/android` in Android Studio and run on an **emulator** (or a phone, see below).

**Accounts**

- `npm run seed:demo` (`prisma/seed-demo.ts`) builds the Figma story with accounts ending in `@demo.servicescout.id`, password `demo1234`: Rina (customer, bookings in every state, a Family plan), Budi (certified, top-rated technician with a new request), Andi (promoted technician), technicians waiting for verification, a suspended customer, and an admin. Running it again deletes only those accounts and rebuilds them with dates relative to now. The README lists what each account shows.
- `npm run prisma:seed` (`prisma/seed.ts`) creates the categories and the older test accounts (`customer@`, `technician@`, `admin@servicescout.com`, password `password123`).

**API address in the app** (`app/build.gradle.kts`, read into `BuildConfig.API_BASE_URL`)

| Build | Default | Change it with (`apps/android/local.properties` or `-P`) |
|---|---|---|
| debug | `http://10.0.2.2:4000/` (the emulator's name for the computer) | `servicescout.devApiUrl=http://<computer's LAN IP>:4000/` for a phone on the same Wi-Fi |
| release | `https://api.servicescout.invalid/` (fails on purpose) | `servicescout.apiUrl=https://…` (must be HTTPS) |

Plain HTTP is allowed only in debug builds (`src/debug/res/xml/network_security_config.xml`); release builds are HTTPS-only. Release signing reads `apps/android/keystore.properties` (template in `keystore.properties.example`); both it and the `.jks` are gitignored. The README's "Release build" section has the Play Store steps.

**Tips**

- To test the whole loop, log in as the customer and book a technician, then log out and log in as the technician to accept it.
- A technician must be **online** to appear in matches. If matches are empty, log in as the technician and tap the center button.
- `npx prisma studio` in `services/api` gives you a browser view of the database.
- **To onboard a new technician end to end:** register as a technician, upload documents in Profile → Verification documents, then log in as the admin and approve them. Back as the technician, set the work location, pick categories, and go online.
- On the emulator, set a GPS position first (Extended controls → Location, or `adb emu geo fix <lng> <lat>`).
- **Paying in the sandbox:** Midtrans's test card `4811 1111 1111 1114` (any future expiry, CVV `123`) or the simulators on docs.midtrans.com.
- **Forgot password:** without email setup, the 6-digit code is printed in the API's terminal (the app then says so on the code step).
- Apply new migrations with `npx prisma migrate deploy`. It only runs pending migrations and never resets the database (`migrate dev` may offer a reset if it detects drift).
- Never delete the Docker volume `servicescout_pgdata` unless you want to lose all local data.

### Automated tests

| Suite | Command | What it needs |
|---|---|---|
| API (`services/api/test`) | `npm test` in `services/api` (`npm run test:watch` while editing) | The Docker database running. Tests use their own database, `servicescout_test`, created and migrated on the first run |
| Android (`app/src/test`) | `./gradlew :app:testDebugUnitTest` in `apps/android` | Nothing else: plain JVM tests, no emulator |

- **API tests call the real Express app** (`src/app.ts`) through supertest, against a real Postgres. Each file starts from empty tables and builds what it needs with the factories in `test/helpers.ts`. The setup refuses any database whose name doesn't end in `_test`, so the demo data can't be wiped by accident.
- **Midtrans is mocked** (`test/midtrans.ts`): no network and no keys. Notifications are signed with a dummy key, so the signature check is still tested.
- **What's covered:** login, suspension and password reset; the booking flow (time-proposal limit, cancel, on the way, extra charges, the check-fee stop, review); matching; pricing rules; payments (signature, Midtrans as the source of truth, one PAID event when checks arrive together, retry after expiry); notifications; maintenance plans (activation, the 4.7★ rule, first come first served). On Android: formatters, error messages, fees from `RemoteConfig`, the Home hero priority and the notification "new" marks (including the reset on login).
- **CI:** `.github/workflows/tests.yml` runs both suites on every push and pull request, with Postgres as a service container. Results are on the repo's Actions tab.
- **When you change a business rule, change or add its test.** A failing test after a deliberate change is expected; a failing test after an unrelated change is a bug.

---

## 11. Known gaps and gotchas

Verified against the current code.

**Decisions the team still has to make**

- **Prices are examples:** Promoted (Rp 25.000 a week, Rp 50.000 for 2 weeks, Rp 100.000 a month), the Verified badge (Rp 49.000 a year, in `PROMOTION_PLANS`, not editable in the app) and plans (Home Rp 540.000/year, Family Rp 1.290.000/year, Business Rp 450.000/month, editable in AD10).
- **Email provider:** codes go out through any SMTP server in `.env`. For production pick a sending service and set up its domain (SPF/DKIM) so codes don't land in spam.
- **Do documents gate approval?** Today an admin can approve a technician whose documents are still in review; only the Certified badge depends on a document.
- **Is a boost worth buying?** It only breaks ties after rating in matching, which keeps matching fair but makes the effect small.

**Not built yet**

- Plan renewal or cancelling (a plan simply expires).
- Creating admins from the app (only the seeds create them).
- Push notifications need the two Firebase files (see the README). Without them the app and API still run, and updates show in the notification list when a screen opens.

**Behaviour to know**

- **Start/complete have no time checks.** A technician can start a job days early (handy for demos).
- **Live location only flows while the technician's Job screen (T5) is open.** There is no background location service; the customer's map shows how old the last position is.
- **Chat and payment status poll** every 5 seconds while their screen is open (no WebSocket). Push only alerts the phone; the open screen still gets its data by polling.
- **Midtrans can't reach a laptop.** The notification webhook needs a public URL (deploy, or a tunnel such as ngrok). Locally the app still gets the result: `/pay/refresh` asks Midtrans directly when the customer comes back and every 5 s while a payment page is open.
- **Payment checks can arrive together** (resume check, 5 s poll, webhook). Bookings, boosts and plans are only marked paid while the row is still pending, so a payment is applied once.
- **Address search uses Nominatim's public server**, one request per second for the whole API (with a cache). Many people searching at once would queue; a busy server answers 503 and the app asks to try again.
- **Earnings "this month"** counts a job in the month it ended (its `COMPLETED` or `STOPPED` event).
- **Only technicians who declined are skipped in matching.** After a customer cancel, that technician can be suggested again, on purpose.
- **Uploaded photos come back as `/uploads/...`.** The app turns them into full URLs with `mediaUrl()` (`data/remote/ApiUrls.kt`), and they are stored on the API's disk (`services/api/uploads`), so a deployed API needs persistent storage.
- **The native date and time pickers stay light** in dark mode (they come from the XML theme), and the first frame before Compose draws follows the phone's theme, not the in-app Appearance choice.

**Setup gotchas**

- **`JWT_SECRET` falls back to `fallback-secret`** if `.env` is missing it. Fine locally, never in production.
- **R8 (minify) is off** for release builds: Retrofit and kotlinx.serialization need keep rules that haven't been tested yet, so the release APK is larger than it could be.
- Docker Desktop must be running before `docker compose up -d`; after a reboot, start it and the `servicescout-db` container comes back on its own.

---

## 12. Suggested reading order

If you are new to the code, read these files in this order. Each one builds on the previous.

1. `services/api/prisma/schema.prisma`: what data exists.
2. `services/api/src/app.ts`, then `src/routes/booking.routes.ts`: how URLs map to code.
3. `services/api/src/services/booking.service.ts`: every booking rule in one place.
4. `services/api/src/services/repairRequest.service.ts`: matching.
5. `apps/android/.../data/model/Models.kt` and `data/remote/CustomerApi.kt`: the same data from the app's side.
6. `apps/android/.../ui/navigation/NavGraph.kt`: every screen and how they connect.
7. `apps/android/.../ui/components/Status.kt`: how raw statuses become what users see.
8. One full feature end to end, e.g. `ui/customer/RepairRequestScreen.kt` → `RepairRequestViewModel.kt` → `CustomerRepository.kt` → `POST /repair-requests`.
9. `apps/android/.../ui/theme/` and `ui/components/`: the building blocks every screen uses.
