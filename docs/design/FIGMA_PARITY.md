# Figma parity check

Phase 16, checked 19 Nov 2026 against the Figma page **03–07 Screens & flows 2**. Each screen was compared side by side with the app on the emulator (demo data from `npm run seed:demo`), in light mode and, for a sample, dark mode.

**Legend:** ✅ matches · 🔧 fixed in this phase · ➕ the app does more than the frame (kept on purpose) · ⚠️ open: needs a product decision

## Screens

| Screen | Figma frame | Result | Notes |
|---|---|---|---|
| A5 Forgot password | `133:7759` and the next three | ✅ | Same title, copy and button. The code and new-password steps follow the same layout |
| C2 Pick location / Map | `133:7630` | ✅ ➕ | Real OpenStreetMap tiles instead of the placeholder grid. Saved-address chips (Home, Office) and a "turn on location" hint are extra |
| C4 No technicians found | `133:7084` | 🔧 | Tip copy now matches ("Pick a later time", "We'll tell you when one is online") and the bell icon is the ringing one. "Notify me when one is free" works since phase 15 |
| C10 Notifications | `133:5532` | ✅ | The frame shows the empty state, which the app has with the same copy. The filled list is extra (it isn't drawn in Figma) |
| C15 Maintenance plans | `133:8734` | 🔧 ⚠️ | Prices now use the sans title like the frame. Same headline, perks and cards. The "Most popular" badge and "Save 10%" lines are missing (see open decisions) |
| C15 Plan checkout | `133:9303` | ✅ ⚠️ | Same plan, units, first visit and address sections. The app takes the address as text with a pin instead of a saved-address row, and shows only "Pay today" without the visits × units and discount lines (see open decisions) |
| C15 My plan | `133:8782` | 🔧 ➕ | Plan name now uses the sans title like the frame, ring slightly bigger. The list of all four visits (with their own reschedule) is extra |
| T7 Profile | `133:6224` | ✅ ➕ | Rows have subtitles (documents accepted, "Stand out in matching"), plus Appearance, Help and the work location. Base price isn't editable: prices come from AD9 |
| T8 Verification documents | `133:8561` | ⚠️ | See open decisions |
| T9 Boost your profile | `133:8620` | ⚠️ | See open decisions |
| T10 Jobs / Plan visits | `133:8828` | ✅ | The banner says "the amount shown" instead of a fixed Rp 120.000, because the share depends on the plan |
| T10 Plan visit / Detail | `133:9393` | 🔧 ➕ | Bigger ring and time, checklist without dividers like the frame. Status chip and a Call button are extra |
| AD1 Dashboard | `133:6446` | ✅ ➕ | Same cards; bookings today, platform totals and revenue are extra (phase 9) |
| AD3 Technician review | `133:9048` | ✅ | Same layout. The document list follows T8, so it changes with that decision |
| AD9 Pricing rules | `133:8893` | 🔧 ⚠️ | Added a read-only Platform card (service fee 12%, check visit fee 8%). Standard prices stay in Categories; see open decisions |
| AD10 Subscription plans | `133:8971` | 🔧 | Bigger spheres, revenue in "jt" like the frame, prices in the sans title, "Add plan" without an icon. The third sphere is Plans, not Renewal (see open decisions) |

## Open decisions

These differ in what the product does, not in how it looks, so they need the team's call before changing code.

1. **T8 / AD3 documents.** Figma has three required steps (ID card, selfie, tools & workspace), an optional certificate and portfolio, a progress bar and "Submit for review". The app has ID card, selfie and an optional certificate, and the admin reviews each upload as it comes. Adding the other two means new document types in the API and in AD3.
2. **T9 products.** Figma sells a yearly *Verified badge* (Rp 49.000) and a weekly *Promoted profile* (Rp 25.000 a week, 1 / 2 weeks / 1 month). The app sells Promoted only, at Rp 49.000 for 7 days or Rp 149.000 for 30 days. Both sets of prices are examples; pick one.
3. **AD9 standard prices and service fee.** Figma lists the standard price per category on AD9 and shows a 5% service fee. The app edits standard prices in Categories (AD6) and uses the agreed 12% / 8% commission.
4. **AD10 renewal rate.** Figma shows a renewal percentage. Nobody has renewed yet (plans can't be renewed in the app), so the app shows the number of plans instead.
5. **C15 savings.** Figma says "Save 10%" / "Save 15%", marks one plan "Most popular" and shows a discount line at checkout. That needs a rule for the normal price a plan is compared with (for example visits × units × the category price), and a rule for which plan is "most popular". Without them the app would show made-up numbers, so it leaves them out.

## Screens with no frame yet

Built in phases 11–15 and not drawn in Figma: Help, Saved addresses, profile photo, plan visit reschedule, plan chat, the notification permission prompt and the push notifications themselves. Making their frames was planned for this phase but is blocked: the Figma MCP Starter plan ran out of calls, and the browser session isn't logged in to Figma, so nothing can be written to the file.
