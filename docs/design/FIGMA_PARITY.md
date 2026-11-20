# Figma parity check

Phase 16, checked 19 Nov 2026 against the Figma page **03–07 Screens & flows 2**. Each screen was compared side by side with the app on the emulator (demo data from `npm run seed:demo`), in light mode and, for a sample, dark mode.

**Legend:** ✅ matches · 🔧 changed in this phase to match · ➕ the app does more than the frame (kept on purpose) · ⏭️ left out (see the end)

## Screens

| Screen | Figma frame | Result | Notes |
|---|---|---|---|
| A5 Forgot password | `133:7759` and the next three | ✅ | Same title, copy and button. The code and new-password steps follow the same layout |
| C2 Pick location / Map | `133:7630` | ✅ ➕ | Real OpenStreetMap tiles instead of the placeholder grid. Saved-address chips (Home, Office) and a "turn on location" hint are extra |
| C4 No technicians found | `133:7084` | 🔧 | Tip copy matches ("Pick a later time", "We'll tell you when one is online"), ringing bell icon. "Notify me when one is free" works since phase 15 |
| C4 Matches, C5 profile | — | 🔧 | A technician with the Verified badge (T9) shows a Verified pill next to Saved / Certified / Promoted |
| C10 Notifications | `133:5532` | ✅ | The frame shows the empty state, which the app has with the same copy. The filled list is extra |
| C15 Maintenance plans | `133:8734` | 🔧 | Prices in the sans title. "Most popular" goes on the plan most customers are on. Yearly plans say "Save N% vs booking each time": the plan used in full (its services in turn up to the unit limit) against booking every visit at standard prices. Monthly plans show no saving |
| C15 Plan checkout | `133:9303` | 🔧 | Starts with the plan's full set of units (e.g. AC, Water Heater, AC 2), so the visits × units line and the plan discount show like in the frame. Removing units updates both. Address is typed with a pin instead of a saved-address row |
| C15 My plan | `133:8782` | 🔧 ➕ | Plan name in the sans title, slightly bigger ring. The list of all visits (each can be rescheduled) is extra, and so is the Renew card: in the last 30 days of a plan, and for 30 days after it ended, the customer can pay for another period on Midtrans; the new visits follow on from the current ones |
| T7 Profile | `133:6224` | ✅ ➕ | Rows have subtitles, plus Appearance, Help and the work location. Base price isn't editable: prices come from AD9 |
| T8 Verification documents | `133:8561` | 🔧 | Rebuilt like the frame (portfolio up to 6 photos, "N of 6", each removable): "N of 3 required steps done" with a bar, a Required card (ID card, selfie with ID, tools & workspace) and an "Optional · earns more" card (certificate, portfolio), each row with Upload or its status, and "Submit for review" once the three required photos are in. Approved technicians don't see the button; a new photo goes straight back to review |
| T9 Boost your profile | `133:8620` | 🔧 | Rebuilt like the frame: "Get seen by more customers", a Verified badge card (Rp 49.000 a year, needs an accepted certificate, shows Active until …) and a Promoted profile card (Rp 25.000 a week; 1 week, 2 weeks or 1 month) with the perks and the buy button inside the card. Both pay through Midtrans |
| T10 Jobs / Plan visits | `133:8828` | ✅ | The banner says "the amount shown" instead of a fixed Rp 120.000, because the share depends on the plan |
| T10 Plan visit / Detail | `133:9393` | 🔧 ➕ | Bigger ring and time, checklist without dividers. Status chip and a Call button are extra |
| AD1 Dashboard | `133:6446` | ✅ ➕ | Same cards; bookings today, platform totals and revenue are extra |
| AD3 Technician review | `133:9048` | 🔧 | Lists the same five documents as T8 (tools & workspace and portfolio added); the portfolio row says how many photos it has |
| AD9 Pricing rules | `133:8893` | 🔧 | "Standard price per category" is listed and edited right here (same data as Categories). The Platform card shows the service fee (12%), the check visit fee (8%) and the Verified badge (Rp 49.000 / yr). Each change saves on its own, so there is no "Save changes" button |
| AD10 Subscription plans | `133:8971` | 🔧 | Bigger spheres, revenue in "jt" (renewals included), prices in the sans title, "Add plan" without an icon. The third sphere is Renewal %: plans renewed out of those that came up for renewal (until one has, it shows the number of plans) |

## Left out

- **Service fee 5% (AD9).** The app keeps the agreed 12% commission and 8% on check fees.
- **"Shown first in matches within 5 km" (T9).** Matching still ranks by rating first, so the perk says "Shown first in matches when ratings are tied".

## Screens added to Figma

Screens built in phases 11–17 that Figma didn't have now have frames in the section **11 Added screens (phases 11–17)** at the bottom of the page. They are copies of existing frames (same components, text styles and color variables) changed to match the app:

| Frame | Based on | Shows |
|---|---|---|
| C17 Saved addresses | C11 Edit profile | Home (default) and Office, the default-address note, Add address |
| C18 Help | C11 Edit profile | Common questions and the WhatsApp / email contacts |
| C13 Chat / Plan | C13 Chat | The plan chat: "Family plan · visit 2 of 4" on top instead of a booking |
| C15 My plan / New time requested | C15 My plan / Active | A new time waiting for the technician's answer |
| C15 My plan / Renew | C15 My plan / Active | An ended plan with the Renew card and "See other plans" |
| P1 Push notifications | C1 Home | Push notifications over the dimmed home screen |

Edit profile with a photo, T8 portfolio and AD10 renewal were already drawn. Screenshots of the app for all of these are in `docs/design/screens/`.
