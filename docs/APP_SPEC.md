# PaceBand (`pace-band`) — Bespoke Commercial Google Play Specification

- **Global Portfolio Number:** App #23 of 150 (Wave 1 · Position #23/30)
- **Package ID:** `com.northfield.paceband`
- **Google Play Title (`<= 30` chars):** `PaceBand: VDOT & Race Fuel`
- **Cluster & Pillar:** `C2` — Endurance Sports, Precision Athletics, Climbing, Cycling & Dive Logs (Pillar C — High-Habit Prosumer, Study, Mastery & Creator Workbenches)
- **Research Rubric Score:** **92/100**
- **Firebase Blaze Project:** `fleet-02-maani`
- **Identity Platform Auth Tenant ID (`FIREBASE_TENANT_ID`):** `pace-band-rdow5`
- **Named Cloud Firestore Database ID (`FIRESTORE_DATABASE_ID`):** `pace-band`
- **Privacy Policy URL:** `https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#pace-band`

---

## 1. Market Research & Competitor Gap Evidence
- **Value Proposition:** Offline VDOT pace zones, negative-split wrist bands & race gel timing.
- **Competitor Gap Verified:** V.O2 (VDOT) Android reviews complain about UI glitches, rigid Jack Daniels paces for trail/endurance profiles, and awkward recurring paywalls, while marathon pace-band generators on Play are ad-filled web wrappers that lack integrated carb/sodium/hydration gel scheduling and offline split-band export.
- **Primary ASO Keyword:** `vdot pace calculator`
- **Secondary ASO Keywords:** `marathon pace band`, `negative split calculator`, `trail running gel timer`, `race fueling planner`

## 2. Strictly Bespoke UX & Visual Identity (ZERO Starter Templates Allowed)
- **UX Navigation Paradigm (Build Ground-Up):** **Split-Pane Pace & Fuel Timeline**
- **Design Archetype:** Swiss Utility
- **Verified Light/Dark Brand Palette (`>= 4.5:1` WCAG Contrast):**
  - Light Surface: `#F7F5F0` · Dark Surface: `#0E1217`
  - Primary Accent: `#E85D04` · Secondary Accent: `#1B4965`
- **Typography Pairing:** Space Grotesk (tabular numerals) + Inter (use `fontFeatureSettings = "tnum"` on all numeric metrics/calculators).
- **Signature Custom Compose `Canvas` / Interactive Control:** Interactive Split-Curve Ribbon Canvas allowing runners to drag negative-split surge/conservation control points along the race elevation profile with live haptic ticks and instant checkpoint recalculation
- **Native Android Superpower:** Jetpack Glance Home Screen Widget (Target Race Countdown + Today's VDOT Pace Zones) & Printable 1:1 Wrist Pace-Band PDF via Android PrintManager
- **Permissions Policy:** None (zero sensitive runtime permissions; use zero-permission Android Photo Picker where image import is needed)

## 3. Core Pure-Kotlin Domain Engine
Implements Jack Daniels VDOT velocity/VO2max regression equations (VO2 = -4.60 + 0.182258*v + 0.000104*v^2; %VO2max = 0.8 + 0.1894393*e^(-0.012778*t) + 0.2989558*e^(-0.1932605*t)), grade-adjusted trail pace (GAP) slope cost polynomial, customizable negative-split curve (linear or back-half fade/surge delta in sec/km), and hourly carb (g/hr), fluid (mL/hr), and sodium (mg/hr) gel-timing planner stored in Room (RacePlanEntity, SplitCheckpointEntity, FuelItemEntity).

## 4. Two-Tier Commercial Value & Monetization (Google Play Billing Library v8)

### Generous Free Tier (100% Offline-Capable, Zero Forced Login, Zero Ads)
- 100% offline VDOT training-pace zone calculator (Easy, Marathon, Threshold, Interval, Repetition) from any race distance with zero login wall or ads
- Interactive negative-split & grade-adjusted marathon/half/50K pace-band builder with kilometer and mile toggle
- Per-checkpoint carbohydrate, fluid, and sodium gel alarm timeline with instant local CSV/text clipboard share
- One-tap race countdown & target VDOT Glance home-screen widget showing today's prescribed training pace zones

### High-Converting Paid Pro Tier (`com.android.billingclient:billing-ktx:8.0.0`)
- **Play Billing Product IDs & Pricing:**
  - Monthly Subscription (`paceband_pro_monthly`): `$3.99/mo`
  - Annual Subscription (`paceband_pro_yearly`): `$24.99/yr` *(highlighted best-value plan)*
  - Lifetime One-Time Unlock (`paceband_pro_lifetime`): `$49.99`
- **Pro Features:**
- AI Course Profile & Aid-Station Fueling Planner via Firebase AI Logic (gemini-2.5-flash) parsing elevation charts and gel labels into structured fueling checkpoints
- Multi-device encrypted race-plan & benchmark sync via Firebase Auth (Google Sign-In) and Cloud Firestore
- Waterproof-ready 1:1 printable wrist pace-band PDF (tyvek/laminate cut-lines with aid-station & gel icons) and branded coach briefing sheet
- Multi-season VDOT progression curve, heat/altitude pace-derating matrix, and unlimited saved marathon/ultra race plans
- **Firebase AI Logic (`com.google.firebase:firebase-ai` -> `gemini-2.5-flash`):**
  Multimodal Race Course & Nutrition Label Parser (gemini-2.5-flash): imports a marathon/trail elevation profile PDF or race aid-station map image plus gel wrapper nutrition photo to return structured JSON aid-station kilometer markers, climb-adjusted negative-split targets, and exact carb/caffeine/sodium intake schedule.
  *(Must support deterministic offline/CI preview fallback when `google-services.json` is absent in untrusted PR CI or device is offline, and live `Firebase.ai.generativeModel("gemini-2.5-flash")` when `google-services.json` is present!)*
- **Multi-Device Cloud Sync (Identity Platform Tenant + Named Firestore DB):**
  - Tenant-scoped `FirebaseAuth`: `FirebaseAuth.getInstance().apply { tenantId = BuildConfig.FIREBASE_TENANT_ID }` + Google Credential Manager sign-in (strictly optional in Settings/Sync — never block cold start!).
  - Named `FirebaseFirestore`: `FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)` syncing owner-scoped collections (`race_plans`, `vdot_benchmarks`, `fuel_presets`) under `/users/{uid}/records/<collection>/items/{docId}`, `/users/{uid}/backups/{docId}`, `/users/{uid}/preferences/{docId}`, and `/users/{uid}/ai_history/{docId}`.

## 5. Required Skills for This App's Dedicated Builder Chat
- `android-design-craft`
- `ui-ux-craft`
- `firebase-ai-logic-basics`
- `firebase-auth-basics`
- `firestore-rules-author`
- `android-qa-testing`
- `android-release-aso`
- `release-readiness-gate`

## 6. Mandatory Maestro KVM E2E Flows
- `.maestro/01-vdot-calculator-flow.yaml`
- `.maestro/02-negative-split-fuel-band.yaml`
- `.maestro/03-pdf-band-export-pro-switch.yaml`
