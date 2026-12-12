# KuryenTipid

**KuryenTipid** is a fast, offline-first native Android electricity bill estimator built with Kotlin, Jetpack Compose, and Material 3 for Philippine households, students, dormers, and seniors.

It translates everyday appliance usage into clear daily and monthly peso (`₱`) and kWh estimates, splits shared and personal loads across roommates or family members, cross-checks estimates against actual electric meter readings, and exports clean monochrome breakdown cards.

---

## Features

- **Home & Live Bill Estimator**
  - Pre-loaded with a Philippine starter household (Stand/Desk Fan, Inverter Refrigerator, Rice Cooker, LED Light Bulbs, Wi-Fi Router) defaulted to **CASURECO I (`₱12.40/kWh`)**.
  - Instant recalculation of **Estimated Monthly Bill**, **Daily Cost**, and **Monthly Usage (kWh)** using `48dp` `-` / `+` daily-hour steppers (`0.5h` increments).
  - Visual monochrome proportion bars and semantic wattage draw badges (`Low draw` / `High draw`).
- **Add / Edit Appliance Modal**
  - **11 Quick-Pick Philippine Presets** with realistic default wattages and runtime hours.
  - Custom fields for Name, Wattage (`W`), Quantity, Hours/Day (`0.5–24h`), Days/Week (`1–7d`), **Inverter Compressor** duty-cycle factor (`50%`, `65%`, `80%`), uniform monochrome vector icon picker, and **Shared vs. Member** assignment.
- **Rates & Household Bill Splitter**
  - Editable `₱/kWh` input with quick-fill presets for **CASURECO I–IV**, **MERALCO**, **VECO**, **Davao Light**, and **Custom** (labeled as editable estimates).
  - **Even Split** (`1–20` people) and **Shared + Personal Split** (shared appliances divided equally across household members plus each member's assigned personal appliances).
- **Meter Reading Cross-Check**
  - Compare consecutive **Previous** and **Current** kWh meter readings over a configurable billing period (`1–60` days) against your appliance list projection, highlighting `kWh` and `₱` variance.
- **Shareable Monochrome Breakdown Card**
  - Preview and share a high-resolution monochrome PNG receipt card via Android's native share sheet (zero storage permissions required) or export as plain text.
- **All-Ages Ergonomics & Theme Modes**
  - **Plus Jakarta Sans** bundled locally with tabular numerals (`tnum`) so figures stay steady during stepper taps.
  - `14sp` minimum metadata text floor, `48dp` minimum touch targets, adaptive `NavigationBar` / `NavigationRail` layout, and a top-bar switcher for **Light**, **OLED Dark**, and **System** themes.

---

## Calculation Formulas

For each appliance $i$:

$$\text{Daily kWh}_i = \frac{\text{Watts}_i \times \text{HoursPerDay}_i \times \text{Quantity}_i \times \text{DutyCycle}_i}{1000}$$

$$\text{Monthly kWh}_i = \text{Daily kWh}_i \times \left(\frac{\text{DaysPerWeek}_i}{7} \times 30\right)$$

$$\text{Monthly Cost}_i = \text{Monthly kWh}_i \times \text{RatePerKwh}$$

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material Design 3
- **Architecture:** MVVM (`AndroidViewModel` + `StateFlow`) with pure-Kotlin calculation engine (`BillCalculator`)
- **Local Persistence:** Jetpack DataStore Preferences + Moshi JSON serialization (100% offline, zero login)
- **Testing:** JUnit 4 + Robolectric (`BillCalculatorTest`, `ExampleRobolectricTest`)
- **CI/CD:** GitHub Actions (`.github/workflows/android-build.yml`) running `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` to upload `app-debug.apk` artifacts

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
