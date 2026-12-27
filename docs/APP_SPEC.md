# CoastRunway (`coast-runway`) — Bespoke Commercial Google Play Specification

- **Global Portfolio Number:** App #27 of 150 (Wave 1 · Position #27/30)
- **Package ID:** `com.northfield.coastrunway`
- **Google Play Title (`<= 30` chars):** `CoastRunway: FIRE & SWR Lab`
- **Cluster & Pillar:** `C4` — Personal Wealth Modeling, Tax/Freelance Ops, Home Lifecycle & Travel Planning (Pillar C — High-Habit Prosumer, Study, Mastery & Creator Workbenches)
- **Research Rubric Score:** **93/100**
- **Firebase Blaze Project:** `fleet-02-maani`
- **Identity Platform Auth Tenant ID (`FIREBASE_TENANT_ID`):** `coast-runway-8lq0d`
- **Named Cloud Firestore Database ID (`FIRESTORE_DATABASE_ID`):** `coast-runway`
- **Privacy Policy URL:** `https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#coast-runway`

---

## 1. Market Research & Competitor Gap Evidence
- **Value Proposition:** Offline Coast-FIRE, Barista-FIRE & sequence-of-returns stress simulator
- **Competitor Gap Verified:** Google Play FIRE calculators (e.g., FIRE Calculator - Retire Early, FIRE Money Manager) receive 1-star complaints for locking sequence-of-returns stress tests behind repetitive ads or recurring subscriptions, while forcing tedious manual entry compared to desktop tools like FICalc. CoastRunway gives offline Coast/Barista-FIRE + crash-year simulations free with zero ads, and uses Gemini 2.5 Flash to import brokerage statements.
- **Primary ASO Keyword:** `FIRE calculator retire early`
- **Secondary ASO Keywords:** `coast fire calculator`, `safe withdrawal rate simulator`, `sequence of returns risk`

## 2. Strictly Bespoke UX & Visual Identity (ZERO Starter Templates Allowed)
- **UX Navigation Paradigm (Build Ground-Up):** **Interactive Dual-Axis Simulation Canvas with Bottom Parameter Dock**
- **Design Archetype:** Nordic Actuarial Ledger — crisp editorial serif milestones paired with tabular slate financial grids and calm muted emerald accents
- **Verified Light/Dark Brand Palette (`>= 4.5:1` WCAG Contrast):**
  - Light Surface: `#F7F8F6` · Dark Surface: `#0F1412`
  - Primary Accent: `#1B6B4A` · Secondary Accent: `#D97706`
- **Typography Pairing:** Newsreader (Milestone Display) + Inter (UI) + JetBrains Mono (Tabular Numerals) (use `fontFeatureSettings = "tnum"` on all numeric metrics/calculators).
- **Signature Custom Compose `Canvas` / Interactive Control:** Pinch-and-scrub Sequence-of-Returns Fan Chart with a draggable Bear-Market Crash Year marker updating survival odds in real time
- **Native Android Superpower:** Glance Home-Screen Widget displaying Coast-FIRE % completion bar, Freedom Date countdown, and safe monthly draw
- **Permissions Policy:** None (zero sensitive runtime permissions; use zero-permission Android Photo Picker where image import is needed)

## 3. Core Pure-Kotlin Domain Engine
Deterministic Kotlin/Coroutines retirement engine computing Coast-FIRE target, Barista-FIRE gap-income offset, Guyton-Klinger guardrail withdrawal rules, inflation-adjusted real returns, and 1,000-path sequence-of-returns Monte Carlo simulations offline in <40ms.

## 4. Two-Tier Commercial Value & Monetization (Google Play Billing Library v8)

### Generous Free Tier (100% Offline-Capable, Zero Forced Login, Zero Ads)
- 100% offline Coast-FIRE, Barista-FIRE & Safe Withdrawal Rate calculator with zero login or ads
- Interactive Sequence-of-Returns fan chart with draggable retirement crash-year stress marker
- Full single-portfolio inflation, tax-drag & Social Security/pension milestone modeling
- Plain-text & CSV year-by-year runway schedule export

### High-Converting Paid Pro Tier (`com.android.billingclient:billing-ktx:8.0.0`)
- **Play Billing Product IDs & Pricing:**
  - Monthly Subscription (`coastrunway_pro_monthly`): `$4.99/mo`
  - Annual Subscription (`coastrunway_pro_yearly`): `$34.99/yr` *(highlighted best-value plan)*
  - Lifetime One-Time Unlock (`coastrunway_pro_lifetime`): `$59.99`
- **Pro Features:**
- Gemini 2.5 Flash brokerage PDF/screenshot portfolio & expense-ratio parser
- Multi-device encrypted backup & sync via Firebase Auth (Google Sign-In) and Cloud Firestore
- Side-by-side multi-scenario comparison matrix (Coast vs Barista vs Full FIRE)
- Branded multi-page PDF Retirement Runway & Guardrail Report export
- **Firebase AI Logic (`com.google.firebase:firebase-ai` -> `gemini-2.5-flash`):**
  Gemini 2.5 Flash Brokerage Statement & Allocation Parser: extracts asset-class weights, fund expense ratios, and dividend yields from a user-picked PDF/screenshot into structured JSON for immediate sequence-of-returns modeling.
  *(Must support deterministic offline/CI preview fallback when `google-services.json` is absent in untrusted PR CI or device is offline, and live `Firebase.ai.generativeModel("gemini-2.5-flash")` when `google-services.json` is present!)*
- **Multi-Device Cloud Sync (Identity Platform Tenant + Named Firestore DB):**
  - Tenant-scoped `FirebaseAuth`: `FirebaseAuth.getInstance().apply { tenantId = BuildConfig.FIREBASE_TENANT_ID }` + Google Credential Manager sign-in (strictly optional in Settings/Sync — never block cold start!).
  - Named `FirebaseFirestore`: `FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)` syncing owner-scoped collections (`fire_scenarios`, `portfolio_snapshots`, `withdrawal_plans`) under `/users/{uid}/records/<collection>/items/{docId}`, `/users/{uid}/backups/{docId}`, `/users/{uid}/preferences/{docId}`, and `/users/{uid}/ai_history/{docId}`.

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
- `.maestro/01-coast-fire-baseline.yaml`
- `.maestro/02-crash-year-stress-test.yaml`
- `.maestro/03-pro-scenario-compare.yaml`
