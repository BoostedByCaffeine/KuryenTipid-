# KuryenTipid v2 — UI/UX Overhaul & Feature Expansion Plan

**Repository:** `https://github.com/BoostedByCaffeine/KuryenTipid-.git`  
**Platform:** Native Android (Kotlin + Jetpack Compose)  
**AI Default Model:** `gemini-4-hydrogen` (Google AI Studio / Gemini API)  

---

## 0. Security & API Key Setup (Do This First)

> **CRITICAL SECURITY NOTE:** Because `KuryenTipid-` is a public GitHub repository, **never hardcode or commit your Gemini API key directly into Kotlin files or `build.gradle.kts`**. If a key is pushed to a public repo, Google automatically revokes it.

1. **Local Development (`local.properties`):**
   Add your key to `local.properties` (ensure `local.properties` is in `.gitignore`):
   ```properties
   GEMINI_API_KEY=your_google_ai_studio_api_key_here
   GEMINI_DEFAULT_MODEL=gemini-4-hydrogen
   ```
2. **Gradle Injection (`app/build.gradle.kts`):**
   Read the key via `Properties()` and expose it through `BuildConfig`:
   ```kotlin
   buildConfigField("String", "GEMINI_API_KEY", "\"${localProperties.getProperty("GEMINI_API_KEY", "")}\"")
   buildConfigField("String", "GEMINI_DEFAULT_MODEL", "\"${localProperties.getProperty("GEMINI_DEFAULT_MODEL", "gemini-4-hydrogen")}\"")
   ```
3. **GitHub Actions CI:**
   Store the key in **GitHub Repo → Settings → Secrets and variables → Actions** as `GEMINI_API_KEY` and inject it during the workflow build step.

---

## Phase 1: Immediate Layout & UI Bug Fixes

Fix all existing alignment, clipping, and contrast issues before layering new features:

- [ ] **Household Bill Splitter (`Roommates / Members` row):**
  - Replace the wide label with `Members` and apply `Modifier.weight(1f)` so the `+` stepper button is never clipped off the right edge.
  - Lock both `-` and `+` buttons to fixed `44.dp` chunky squares.
- [ ] **Meter Check (`Billing Period (Days)` row):**
  - Shorten label to `Billing Cycle` with a subtle `Days` caption below it so the `+` button keeps the same width as the `-` button.
- [ ] **Share Bill Breakdown Card Header:**
  - Use `Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween)` so `KuryenTipid` and `CASURECO I • ₱12.50/kWh` never collide.
  - Disable or show a friendly prompt when attempting to share a `₱0` empty bill.
- [ ] **Uniform Row Heights for Paired Controls:**
  - Apply `Modifier.height(IntrinsicSize.Min)` on `Row` containers and `Modifier.fillMaxHeight()` on child chips/inputs for:
    - `Daily Avg` / `Wkday / Wkend` / `7-Day`
    - `Eco 60%` / `Normal 85%` / `Max 100%`
    - `Last Total Bill (₱)` / `Last Total kWh`
    - `Even Split` / `Shared + Personal`
    - `Cumulative Dial` / `Compare Monthly kWh`
- [ ] **Standby Phantom Load Switch Contrast:**
  - Set unchecked track color to `#E5E5EA` (light) / `#3A3A3C` (dark) with a crisp white thumb and `2.dp` shadow elevation.
- [ ] **Utility Rate Preset Grid:**
  - Replace the ragged `FlowRow` with a strict **2-column uniform grid** (`chunked(2)` rows with `Modifier.weight(1f)` per tile) so all providers align cleanly.

---

## Phase 2: Chunky iOS-Style Design System, Motion & Haptics

Transform the flat wireframe look into a tactile, monochrome iOS-inspired interface:

### 2.1 Surfaces & Tokens (`Theme.kt` / `DesignTokens.kt`)
- **Canvas Background:** `#F2F2F7` (Light) / `#000000` (Dark).
- **Elevated Card Surface:** `#FFFFFF` (Light) / `#1C1C1E` (Dark) with `22.dp` rounded corners (`RoundedCornerShape(22.dp)`), dropping thin `1.dp` grey outlines in favor of tonal contrast.
- **Typography:**
  - Section headers: `Bold` / `ExtraBold`, `-0.5.sp` letter spacing.
  - Peso (`₱`) and `kWh` readouts: Apply `fontFeatureSettings = "tnum"` (tabular numerals) to prevent horizontal jitter during live updates.
- **Primary CTAs (`Save Appliance`, `Share Card Image`):** `56.dp` height, `18.dp` corner radius, `SemiBold` text.

### 2.2 iOS-Style Interactive Components
- **Sliding Segmented Control (`ChunkySegmentedControl`):**
  - Single `#E9E9EE` capsule track (`14.dp` radius) with a solid white/black sliding thumb animated via `animateDpAsState` using spring physics.
  - Apply to `Usage Pattern`, `Bill Splitter Mode`, and `Meter Check Mode`.
- **Unified Pill Steppers (`ChunkyStepper`):**
  - House `-`, value readout, and `+` inside one cohesive rounded pill container rather than three separate boxes.
- **Bottom Navigation Bar:**
  - Elevated/frosted dock with heavier filled icons for the active tab and clean monochrome outlines for inactive tabs.

### 2.3 Animations & Haptics
- **`bouncingClickable` Modifier:** Scale to `0.96f` on press and spring back (`Spring.DampingRatioMediumBouncy`, `Spring.StiffnessMedium`).
- **Odometer Number Transitions:** Use `AnimatedContent` vertical slide transitions for total monthly bill and per-person split readouts.
- **Haptic Feedback (`LocalHapticFeedback`):**
  - `HapticFeedbackType.TextHandleMove` on stepper taps, preset picks, and segmented switches.
  - `HapticFeedbackType.LongPress` confirmation pulse on saving an appliance or completing a scan.

---

## Phase 3: Chunky Lightning Brand & Navigation Icon

Soften and thicken the `%` lightning logo so it feels friendly and legible at every size:

- [ ] **Redesign Launcher & App Bar Vector (`ic_kuryentipid_logo.xml`):**
  - Increase the lightning bolt's central body thickness by ~40% to match the visual weight of the two surrounding white circles.
  - Round all 6 vertices (outer tips and inner Z-bend) using smooth cubic Bezier curves so there are no razor-sharp needles.
  - Slightly inset the top and bottom tips from the squircle boundary for balanced padding.
- [ ] **Update `Home` Tab Icon:**
  - Replace the thin Material lightning icon in the bottom bar with a custom `VectorDrawable` matching the new chunky rounded bolt silhouette.

---

## Phase 4: Solving Unscannable Appliances (Hybrid 3-Tier Scanner)

Prevent dead ends when users try to scan ceiling fans, lit LED bulbs, or mounted shower heaters:

1. **Smart Fallback Banner:**
   - After 3.5 seconds of no wattage label detected in the camera viewfinder, slide up a bottom pill: *"Can't reach the sticker? Estimate by type →"*.
2. **Guided "No-Sticker" Wattage Estimator Sheet:**
   - **Lighting / Bulbs:** Type (LED Bulb / LED Tube / Fluorescent) + Brightness (`Small 5–7W`, `Room 9–12W`, `Bright 15–18W`, `Tube 18–36W`).
   - **Ceiling & Exhaust Fans:** Blade size (`36"–42"`, `48"–52"`) + Motor (`Standard AC ~65–75W` vs. `DC Inverter ~25–35W`).
   - **Water Heaters:** Single-point shower (`3,500W`), Multi-point (`4,500W–5,500W`), or Storage tank (`1,500W`) — automatically defaults usage input to **Minutes/day**.
   - **Split-Type Aircons:** Horsepower (`0.75HP` to `2.5HP`) + `Inverter` / `Non-Inverter`.
3. **Box / Model Number Lookup:**
   - Add a **"Scan Model No."** toggle in the scanner that matches common PH brand prefixes (Asahi, Hanabishi, Midea, Panasonic, Carrier, Condura, LG) against a bundled offline JSON lookup table.

---

## Phase 5: Two-Layer AI Assistant (`gemini-4-hydrogen`) & Offline FAQ

Build a fast, reliable assistant that works both offline and online:

### 5.1 Layer 1 — Offline FAQ & Interactive Guide (Zero Latency)
- Accessible from a crisp **Help / Ask AI** icon in the top bar (no cluttered floating chat bubble).
- Searchable monochrome accordion covering:
  - Reading analog vs. digital electric meters.
  - Rated watts vs. real-world inverter/compressor cycling.
  - How `True Rate Helper` captures transmission, system loss, and VAT.
  - `Lifeline 4Ps` and `Senior 5%` eligibility rules.

### 5.2 Layer 2 — Context-Aware Gemini Chat (`gemini-4-hydrogen`)
- **Model:** Default to `gemini-4-hydrogen` via Google AI Studio REST / Android SDK (`BuildConfig.GEMINI_DEFAULT_MODEL`).
- **Context Injection:** Pass a lightweight, anonymized JSON snapshot of the user's current state (utility provider, rate/kWh, appliance list, estimated monthly kWh/₱, and latest meter check delta) in the system instruction.
- **Actionable Chat Cards:** When the user asks about an unscannable appliance (e.g., *"How many watts is a 48-inch ceiling fan?"*), support a structured JSON action block so the chat can render a one-tap **"Add 70W Ceiling Fan"** button directly inside the reply bubble.
- **Offline Graceful Fallback:** If the device has no internet connection, automatically display a subtle banner (*"Offline mode — showing built-in FAQ & guides"*).

---

## Phase 6: First-Time User Tutorial & Onboarding

Replace static slides with a 30-second interactive setup:

1. **First-Launch 3-Step Bottom Sheet (Skippable, stored in DataStore):**
   - **Step 1 — Pick Your Utility:** One-tap selection of local electric coop/provider or custom rate.
   - **Step 2 — Starter Appliances:** Multi-select chunky chips (`Electric Fan`, `Ref`, `Rice Cooker`, `Aircon`, `Wi-Fi Router`) so the user lands on a live, populated dashboard instead of `₱0`.
   - **Step 3 — Meter Check Intro:** Quick visual card explaining how comparing actual meter dials calibrates accuracy.
2. **Contextual Coach Marks:**
   - Show a single dismissible tooltip the *first* time a user interacts with `Power Behavior` or `True Rate Helper`.
   - Add a **"Replay Tutorial"** button inside the Help & FAQ screen.

---

## Phase 7: Premium UX Optimizations

- [ ] **Collapsible Advanced Options in `Add Appliance`:** Keep Name, Wattage, Hours, and Quick Presets visible at the top; tuck `Power Behavior`, `Weekly Schedule`, and `Bill Assignment` behind clean expandable summary rows (`Power Behavior · Steady Load >`).
- [ ] **Minutes Mode (`hrs / mins` toggle):** Allow quick minute-based entry for short-burst high-wattage appliances (kettles, microwaves, water heaters, irons).
- [ ] **"What-If" Tipid Simulator:** Interactive drawer on the Home screen with sliders for the top 3 energy-consuming appliances showing live monthly savings (`Save ₱420/mo`) with an optional *"Apply Changes"* button.
- [ ] **Meter Reading History & Auto-Calibration:** Persist dated meter check entries locally to show a minimalist monochrome monthly history chart and offer one-tap standby load calibration.

---

## Verification & QA Checklist

- [ ] Verify `GEMINI_API_KEY` is excluded from Git history and loads cleanly from `local.properties` / GitHub Secrets.
- [ ] Test all screens on small (`360dp` width) and standard displays to confirm zero clipped buttons or overlapping text.
- [ ] Verify both **Light** and **Dark** themes maintain high contrast on switches, segmented controls, and cards.
- [ ] Test `gemini-4-hydrogen` responses with internet ON, and verify clean fallback to Offline FAQ with Airplane Mode ON.
- [ ] Test fresh install to confirm the 3-step onboarding triggers once and does not reappear after completion.