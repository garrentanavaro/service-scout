# Running ServiceScout online

Locally the database runs in Docker and photos sit in `services/api/uploads/`. To give the app to someone else, the API and database have to be on the internet:

| Piece | Where | Notes |
|---|---|---|
| Database | **Supabase** (PostgreSQL) | Free tier: 500 MB. A project pauses after about a week without use; resume it on the dashboard before a demo |
| Photos | **Supabase Storage** | The API creates a public `uploads` bucket on the first upload. The app keeps showing `/uploads/<name>`; the API redirects it to the Storage file |
| API | **Vercel** (`services/api/vercel.json`) | Free Hobby plan, no card. The Express app runs as one serverless function in Singapore. Alternative with a card: Render (`render.yaml`) |
| Push | Firebase | The key's contents in `FIREBASE_SERVICE_ACCOUNT_JSON` |
| Payments | Midtrans Sandbox | With a public API, the webhook works: set `https://<api>/payments/midtrans/notification` as the Payment Notification URL |

Nothing in the code changes between local and online: only the environment variables do.

## 1. Supabase

1. New project, region **Southeast Asia (Singapore)**. Save the database password in a password manager.
2. **Connect** (top of the project page) shows the connection strings. You need two:
   - **Transaction pooler** (port 6543): add `?pgbouncer=true&connection_limit=1` at the end. This is `DATABASE_URL`.
   - **Session pooler** (port 5432). This is `DIRECT_URL`, used for migrations.
3. **Project settings → API Keys**: the `service_role` key (`SUPABASE_SERVICE_ROLE_KEY`), and the Project URL `https://<ref>.supabase.co` (`SUPABASE_URL`). The service_role key can do anything in the project: never put it in the app or in Git.

## 2. First migration and demo data (from your laptop)

In PowerShell, from `services/api`, with the Session pooler string (it stays in this terminal only):

```powershell
$env:DATABASE_URL = "<session pooler string>"
npx prisma migrate deploy
npm run prisma:seed
npm run seed:demo
Remove-Item Env:DATABASE_URL
```

`prisma:seed` adds the base categories and test accounts that `seed:demo` builds on.

## 3. Vercel

1. vercel.com → sign up with GitHub (Hobby plan).
2. **Add New → Project**, import the `service-scout` repo.
3. **Root Directory**: `services/api`. Framework preset: **Other**. Leave the build settings as they are: Vercel runs `vercel-build` (Prisma client, TypeScript, then migrations over `DIRECT_URL`).
4. **Environment Variables**: `DATABASE_URL`, `DIRECT_URL`, `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, `JWT_SECRET` (required: a long random text, for example the output of `node -e "console.log(require('crypto').randomBytes(48).toString('hex'))"`; without it nobody can log in), the Midtrans keys, `MIDTRANS_IS_PRODUCTION=false`, `FIREBASE_SERVICE_ACCOUNT_JSON` (the whole `firebase-service-account.json` on one line), and optionally `NOMINATIM_USER_AGENT`, `SUPPORT_WHATSAPP`, `SUPPORT_EMAIL`. Vercel accepts a pasted block of `KEY=VALUE` lines.
5. **Deploy**. Then open `https://<project>.vercel.app/config`: it answers with `commissionRate` when the API is up. Every push to GitHub deploys again.

Things that work differently on a serverless host:

- Requests are limited to about 4.5 MB, so a photo bigger than that fails to upload (phone photos are usually smaller once the app sends them).
- Push notifications go out right after the request that caused them (`waitUntil`); the 15-second safety timer from `index.ts` doesn't run there.

## 4. The app

In `apps/android/local.properties` (not committed):

```properties
servicescout.devApiUrl=https://<project>.vercel.app/
```

Then build and share the APK:

```powershell
cd apps/android
.\gradlew :app:assembleDebug --max-workers=2
```

The file is `apps/android/app/build/outputs/apk/debug/app-debug.apk`. A debug APK installs on any Android phone (allow "install unknown apps"). For the Play Store, use a signed release build instead (see the README).

## Good to know

- Photos in the bucket are public to anyone with the link, like `/uploads/` is locally. Use demo pictures, not real ID cards.
- The online database has the demo accounts from the README, admin included. Change their passwords if the repo is public.
- Back to local development: remove the `servicescout.devApiUrl` line (the app goes back to the emulator address) and keep using Docker.
