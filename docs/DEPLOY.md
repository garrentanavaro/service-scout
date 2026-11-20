# Running ServiceScout online

Locally the database runs in Docker and photos sit in `services/api/uploads/`. To give the app to someone else, the API and database have to be on the internet:

| Piece | Where | Notes |
|---|---|---|
| Database | **Supabase** (PostgreSQL) | Free tier: 500 MB. A project pauses after about a week without use; resume it on the dashboard before a demo |
| Photos | **Supabase Storage** | The API creates a public `uploads` bucket on the first upload. The app keeps showing `/uploads/<name>`; the API redirects it to the Storage file |
| API | **Render** (`render.yaml`) | Free web service. It sleeps after 15 minutes idle; the first request then takes about a minute |
| Push | Firebase | The same `firebase-service-account.json`, as a Secret File on Render |
| Payments | Midtrans Sandbox | With a public API, the webhook works: set `https://<api>/payments/midtrans/notification` as the Payment Notification URL |

Nothing in the code changes between local and online: only the environment variables do.

## 1. Supabase

1. New project, region **Southeast Asia (Singapore)**. Save the database password in a password manager.
2. **Connect** (top of the project page) shows the connection strings. You need two:
   - **Transaction pooler** (port 6543): add `?pgbouncer=true&connection_limit=1` at the end. This is `DATABASE_URL`.
   - **Direct connection** or **Session pooler** (port 5432). This is `DIRECT_URL`, used for migrations.
3. **Project settings → API**: the Project URL (`SUPABASE_URL`) and the `service_role` key (`SUPABASE_SERVICE_ROLE_KEY`). The service_role key can do anything in the project: never put it in the app or in Git.

## 2. First migration and demo data (from your laptop)

In PowerShell, from `services/api`, with the direct string (it stays in this terminal only):

```powershell
$env:DATABASE_URL = "<direct connection string>"
npx prisma migrate deploy
npm run prisma:seed
npm run seed:demo
Remove-Item Env:DATABASE_URL
```

`prisma:seed` adds the base categories and test accounts that `seed:demo` builds on.

## 3. Render

1. **New → Blueprint**, pick the GitHub repo. Render reads `render.yaml`.
2. Fill in the variables marked "sync: false": `DATABASE_URL`, `DIRECT_URL`, `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, the Midtrans keys, and optionally `NOMINATIM_USER_AGENT`, `SUPPORT_WHATSAPP`, `SUPPORT_EMAIL`.
3. **Environment → Secret Files**: add `firebase-service-account.json` with the file's contents.
4. Deploy. Every deploy runs the new migrations, then starts the API. Check `https://<name>.onrender.com/config` answers.

## 4. The app

In `apps/android/local.properties` (not committed):

```properties
servicescout.devApiUrl=https://<name>.onrender.com/
```

Then build and share the APK:

```powershell
cd apps/android
.\gradlew :app:assembleDebug --max-workers=2
```

The file is `apps/android/app/build/outputs/apk/debug/app-debug.apk`. A debug APK installs on any Android phone (allow "install unknown apps"). For the Play Store, use a signed release build instead (see the README).

## Good to know

- Photos in the bucket are public to anyone with the link, like `/uploads/` is locally. Use demo pictures, not real ID cards.
- Back to local development: remove the `servicescout.devApiUrl` line (the app goes back to the emulator address) and keep using Docker.
