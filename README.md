# KuryenTipid

**KuryenTipid** is a fast, 100% offline native Android electricity bill estimator built with Kotlin, Jetpack Compose, and Material 3 for Philippine households, students, dormers, and seniors.

It models realistic appliance physics across daily or weekly schedules, scans wattage rating plates and appliances completely offline via on-device ML, splits shared and personal loads across household members, cross-checks actual electric meter dials or month-over-month bills, and exports clean monochrome breakdown cards.

---

## Features

- **Home & Live Bill Estimator**
  - Pre-loaded Philippine starter household defaulted to **CASURECO I (`₱12.50/kWh`)** with a branded **boostedbycaffeine Studios** splash intro.
  - Rounded **Estimated Monthly Bill** with realistic **±12% estimate range**, daily cost, and monthly kWh usage.
  - Quick **On/Off what-if toggle** per appliance, `48dp` `-` / `+` daily-hour steppers (`0.5h` increments) with haptic ticks, **tap-to-type exact hours (`0.0–24.0h`)** dialog, calibrated **High draw** badges, and **swipe-to-delete** with a 4-second **Undo** snackbar.
- **Offline Camera Wattage & Appliance Scanner**
  - **Spec Label Mode (ML Kit Text Recognition + Barcode/QR):** Reads `W`, `kW`, `V × A × 0.85`, and Philippine DOE energy label QR codes offline with 2-frame stabilization and torch toggle.
  - **Appliance Mode (MediaPipe EfficientNet-Lite0):** Recognizes everyday household appliances on-device and looks up realistic Philippine wattage defaults, plus 1-tap quick chips and a Confirmation Bottom Sheet.
- **Physics-Accurate Power Profiles & Weekly Schedules**
  - **13 DOE/Meralco-Calibrated Presets** supporting 5 physics models: `Steady`, `ThermostatCycling`, `InverterAircon` (pull-down + maintenance), `TwoStageThermal` (cook + keep-warm), and `DirectEnergyPerCycle`.
  - Flexible usage schedules: **Daily Avg**, **Weekday / Weekend**, and **7-Day Custom (Mon–Sun)**.
- **Rates, Adjustments, Discounts & Household Bill Splitter**
  - Late-2026 editable Philippine utility presets (**CASURECO I–IV**, **MERALCO** with automatic 200/300/400+ kWh tier step-ups, **VECO**, **ALECO**, **Davao Light**, **Custom**).
  - **True Rate Helper** (`Last Total Bill ₱ ÷ Last Total kWh`), **Standby Phantom Load Toggle** (`+15 kWh/mo`), and **≤100 kWh Discounts** (**Senior Citizen 5%** & **ERC Lifeline 4Ps**).
  - **Even Split** (`1–20` people) and **Shared + Personal Split**.
- **Two-Mode Meter Cross-Check**
  - **Cumulative Dial Mode:** Handles consecutive kWh dial readings (`1–60` billing days) with automatic 4/5/6-digit meter rollover confirmation.
  - **Compare Monthly kWh Mode:** Compares last month's vs. this month's billed kWh (supporting decreases, `%` delta, and `₱` difference).
- **Shareable Monochrome Breakdown Card**
  - Preview and share a monochrome PNG receipt card via Android's native share sheet (zero storage permissions) or plain text.
- **All-Ages Ergonomics & Theme Modes**
  - Bundled **Plus Jakarta Sans** with tabular numerals (`tnum`), `14sp` metadata floor, `48dp` minimum touch targets, adaptive `NavigationBar` / `NavigationRail`, and **Light / OLED Dark / System** theme modes.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material Design 3, AndroidX Core SplashScreen
- **Architecture:** MVVM (`AndroidViewModel` + `StateFlow`) with pure-Kotlin `BillCalculator` physics engine
- **On-Device ML & Vision:** CameraX 1.5, ML Kit Text Recognition & Barcode Scanning, MediaPipe Tasks Vision (`efficientnet_lite0.tflite`) — 100% offline
- **Local Persistence:** Jetpack DataStore Preferences + Moshi JSON serialization (zero login, zero cloud)
- **Testing:** JUnit 4 + Robolectric (`BillCalculatorTest`, `WattageParserTest`, `ExampleRobolectricTest`)
- **CI/CD:** GitHub Actions (`.github/workflows/android-build.yml`) running `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`

---

## Build & Test

Run local JVM unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

Build the debug APK:

```bash
./gradlew :app:assembleDebug
```

The compiled APK is output to `app/build/outputs/apk/debug/app-debug.apk`.
