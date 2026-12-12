# KuryenTipid v2 — Master Upgrade, Optimization & Expansion Specification

**Target Agent Context:** Native Android (`Kotlin`, `Jetpack Compose`, `Material 3`, `Jetpack DataStore`, `CameraX`, `ML Kit`, `MediaPipe Tasks Vision`)  
**Package:** `com.kuryentipid.app`  
**Design Constraint:** Strict monochrome editorial UI (`#FAFAFA` Light / `#0A0A0A` OLED Dark), zero emojis, `1.75dp`-stroke Android Vector Drawables, `tnum` tabular numerals, `48dp` minimum touch targets, `14sp` minimum body/caption size.

---

## 1. Translated User Feedback & Required Fixes

| Original User Feedback (Filipino) | English Translation | Engineering Implementation |
| :--- | :--- | :--- |
| *"add ng slide pag maremove ng appliances"* | **"Add a swipe gesture to remove appliances."** | Wrap each `ApplianceCard` in Material 3 `SwipeToDismissBox` (`enableDismissFromStartToEnd = false`, `enableDismissFromEndToStart = true`). Show a high-contrast monochrome/red-accent delete background with `ic_delete`. Trigger a `Snackbar` with an **Undo** action for 4 seconds to prevent accidental deletions. |
| *"pwedeng i-manual type na lang kung ilang hrs nagagamit hindi yung mag paparapindot ng + button"* | **"Allow manually typing the hours used instead of repeatedly tapping the `+` button."** | Keep `-` and `+` steppers for quick taps, but make the center hours readout (`7h/day`) tappable. Tapping opens an inline `BasicTextField` or compact numeric dialog with `KeyboardType.Decimal` (clamped `0.0..24.0`) so users can type `7.5` or `14` directly. Apply the same manual-entry capability inside `AddApplianceSheet`. |
| *"bakit di inaaccept kapag mas mataas yung previous reading kesa sa current reading e pa'no kung bumaba naman talaga yung sa current reading"* | **"Why doesn't it accept a previous reading higher than the current reading? What if the current reading actually went down?"** | **UX & Logic Fix:** Real electric meters are cumulative (they only count up), *except* during **meter rollover** (e.g., `9995` $\rightarrow$ `0045`), **meter replacement**, or when users mistakenly enter **last month's total kWh** vs. **this month's total kWh** (e.g., `180 kWh` last month vs. `140 kWh` this month). Add a 2-tab mode toggle in Meter Check: **Cumulative Meter Dial** (supports rollover warning + override confirmation) and **Compare Monthly kWh** (accepts any positive values and calculates exact % increase/decrease). |

---

## 2. Core UX & Architecture Optimizations

### 2.1 Handling Variable Daily Usage (e.g., 2h Today, 3h Tomorrow)
Users rarely run a fan or AC for the exact same number of hours every day. Support variable usage without cluttering the default screen:

* **Default Mode (Simple Average):** Users enter their typical daily average (e.g., `2.5h/day`). Add a subtle helper label: *"Tip: If usage varies (e.g., 2h today, 3h tomorrow), enter the average (2.5h) or switch to Weekly Schedule."*
* **Optional Weekly / Split Mode (Inside Edit Appliance Sheet):** Add a toggle for **Usage Pattern**:
  1. `Daily Average` (default: single hours/day + days/week).
  2. `Weekday vs. Weekend` (e.g., Mon–Fri: `2.0h/day`, Sat–Sun: `5.0h/day`).
  3. `Custom 7-Day Schedule` (7 compact day pills `M T W T F S S` where tapping a day sets hours for that specific day; sums exact weekly hours $H_{\text{week}} = \sum_{d=1}^{7} H_d$).
* **Math Integration:**
  $$\text{Effective Monthly Hours} = H_{\text{week}} \times \frac{30}{7}$$

### 2.2 UI Decluttering & Polish (Fixing Clunky Layout)
* **Card Density:** Reduce vertical bloat on `ApplianceCard` by combining wattage, quantity, and monthly kWh into a single clean metadata line (`65W × 2 • 27.3 kWh`).
* **Cleaner Borders & Elevation:** Use `1dp` hairline borders (`#E5E5E5` light / `#262626` dark) with generous inner padding (`16dp`) and `12dp` spacing between cards—remove nested card-inside-card boxes.
* **Motion & Feedback:** Add `Modifier.animateItem()` on `LazyColumn` items, `AnimatedContent` on the hero monthly bill number, and subtle haptic feedback (`HapticFeedbackType.TextHandleMove`) on stepper taps and swipe-to-delete thresholds.
* **One-Handed Ergonomics:** Keep primary actions (`+ Add Appliance`, `Scan Wattage`) reachable in the lower third of the screen.

### 2.3 Branded Loading / Title Screen (`boostedbycaffeine` Studios)
Implement a crisp, fast startup sequence (`~1.2s` total, non-blocking while DataStore loads):
1. **System Splash (`androidx.core:core-splashscreen`):** Matches `#FAFAFA` (light) or `#0A0A0A` (dark) background with the lightning-percentage icon to prevent white-flash on launch.
2. **Branded Compose Title Screen (`SplashScreen.kt`):**
   * **Center:** KuryenTipid lightning-percentage vector emblem (`72dp`) + **KuryenTipid** wordmark (`28sp`, Bold) + subtle tagline *"Know your bill before it arrives."*
   * **Bottom Anchor (`32dp` bottom padding):** Minimal monochrome **boostedbycaffeine** studio emblem (clean `20dp` vector coffee cup + lightning spark) above the studio label **`boostedbycaffeine`** (`13sp`, medium tracking, `#525252` / `#A3A3A3`) and sub-label **`STUDIOS`** (`10sp`, uppercase, wide letter-spacing `2.sp`).

---

## 3. Realistic Philippine Electricity Computation Engine

Upgrades naive nameplate math ($\text{Watts} \times \text{Hours} \times \text{Days} \div 1000$) to a physics-grounded Philippine residential model calibrated against **DOE PELP** labels, **Meralco Power Lab** measurements, and **late-2026 PH utility rates**.

### 3.1 `PowerProfile` Domain Model
Replace flat `dutyCycle` with a backward-compatible `PowerProfile` (keep `ignoreUnknownKeys = true` in `Json` for DataStore safety):

```kotlin
@Serializable
sealed interface PowerProfile {
    /** Fans, LED bulbs, TVs, routers, laptops (steady draw with speed/load factor) */
    @Serializable
    data class Steady(val loadFactor: Double = 1.0) : PowerProfile

    /** Non-inverter AC, non-inverter ref, flat iron, air fryer, oven */
    @Serializable
    data class ThermostatCycling(val onRatio: Double) : PowerProfile

    /** Inverter AC: initial cooling pull-down + throttled compressor maintenance */
    @Serializable
    data class InverterAircon(
        val pullDownHours: Double = 0.75,
        val pullDownFactor: Double = 0.95,
        val maintenanceFactor: Double = 0.35 // 0.30 Night (25-26°C), 0.45 Mixed, 0.60 Day (22-24°C)
    ) : PowerProfile

    /** Rice cooker: active boiling cycle + cycling keep-warm phase */
    @Serializable
    data class TwoStageThermal(
        val activeMinutesPerUse: Double = 25.0,
        val usesPerDay: Int = 2,
        val warmWatts: Int = 35,
        val warmHoursPerDay: Double = 2.0,
        val warmDutyRatio: Double = 0.55
    ) : PowerProfile

    /** Washing machines (kWh/load) or Inverter Refs & Water Dispensers (daily kWh) */
    @Serializable
    data class DirectEnergyPerCycle(
        val kwhPerCycle: Double,
        val cyclesPerWeek: Double
    ) : PowerProfile
}
```

### 3.2 Core Formulas (30-Day Standard Billing Cycle)
Let $Q = \text{quantity}$, $W = \text{nameplateWatts}$, $H = \text{hoursPerDay}$, $D = \text{daysPerWeek} \times \frac{30}{7}$:
* **`Steady`:** $\text{Monthly kWh} = \frac{W \times \text{loadFactor} \times H \times D \times Q}{1000}$
* **`ThermostatCycling`:** $\text{Monthly kWh} = \frac{W \times \text{onRatio} \times H \times D \times Q}{1000}$
* **`InverterAircon`:** With $H_{\text{pull}} = \min(H, \text{pullDownHours})$ and $H_{\text{steady}} = \max(0, H - \text{pullDownHours})$:
  $$\text{Monthly kWh} = \frac{W \times Q \times (H_{\text{pull}} \times \text{pullDownFactor} + H_{\text{steady}} \times \text{maintenanceFactor})}{1000} \times D$$
* **`TwoStageThermal`:**
  $$\text{Monthly kWh} = \left(\frac{W \times \frac{\text{activeMinutesPerUse}}{60} \times \text{usesPerDay}}{1000} + \frac{\text{warmWatts} \times \text{warmDutyRatio} \times \text{warmHoursPerDay}}{1000}\right) \times D \times Q$$
* **`DirectEnergyPerCycle`:** $\text{Monthly kWh} = \text{kwhPerCycle} \times \text{cyclesPerWeek} \times \frac{30}{7} \times Q$
* **Optional Standby Toggle:** Adds $+15.0\text{ kWh/mo}$ ($\approx 21\text{W}$ continuous phantom load).

### 3.3 Calibrated UI Rules & Late-2026 PH Rates
* **Fixed High-Draw Badge:** Never flag low-wattage fans. Require:
  ```kotlin
  val isHighDraw = item.isEnabled && (entry.monthlyKwh >= 40.0 || (item.watts >= 700 && entry.monthlyKwh >= 20.0))
  ```
* **Honest Hero Range:** Round primary monthly bill to the nearest peso (`₱1,480`) and display a $\pm 12\%$ range subtitle (`Est. range: ₱1,300 – ₱1,660 / mo`).
* **Late-2026 Default Rates (`₱/kWh`):** `CASURECO I (₱12.50)`, `CASURECO II (₱13.44)`, `CASURECO III (₱13.20)`, `CASURECO IV (₱13.60)`, `MERALCO (₱15.55 base @ 200 kWh with tiered steps: +0.31 for 201-300, +0.62 for 301-400, +1.19 for 401+)`, `VECO (₱13.10)`, `ALECO (₱13.80)`, `Davao Light (₱10.80)`.
* **True Rate Helper:** 2-field helper (`Last Total Bill ₱` $\div$ `Last Total kWh`) so users don't mistakenly enter only the Generation Charge.
* **Optional $\le 100\text{ kWh}$ Discounts:** Senior Citizen ($5\%$) and ERC Lifeline 4Ps ($0\text{–}50\text{ kWh}: 100\%$, $51\text{–}70\text{ kWh}: 35\%$, $71\text{–}100\text{ kWh}: 20\%$).

---

## 4. App Expansion: Offline Appliance Wattage Scanner

A 100% free, fully offline Android camera feature that detects or estimates household appliance wattage without paid APIs, cloud backends, or custom model training. Every scan acts as an editable pre-fill into `AddApplianceSheet`.

### 4.1 Two-Mode Architecture
1. **Label Mode (Primary / High Accuracy):** Reads printed rating plates (spec stickers) using on-device OCR and scans DOE yellow energy label QR codes.
2. **Appliance Mode (Fallback / Quick Estimate):** Classifies the whole appliance visually using a pre-trained on-device image classifier and maps it to a local wattage lookup table.

### 4.2 Zero-Cost Dependencies (`app/build.gradle.kts`)
```kotlin
dependencies {
    val cameraxVersion = "1.4.0"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    // Bundled ML Kit models (100% offline on first launch)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    // Pre-trained on-device image classifier (no training required)
    implementation("com.google.mediapipe:tasks-vision:0.10.14")
}
```
> **Model Asset:** Place pre-trained `efficientnet_lite0.tflite` (from MediaPipe Model Zoo) in `app/src/main/assets/models/efficientnet_lite0.tflite`.

### 4.3 Scanner System Flow
```text
[Camera Viewfinder]
   ├── Top Bar: Mode Switcher [ Spec Label | Appliance ] + [ Torch Toggle ]
   │
   ├── Mode A: Spec Label (ML Kit OCR + Barcode)
   │      ├── Extracts raw text blocks every ~500ms
   │      ├── Runs WattageParser (W -> kW -> V * A * 0.85 fallback)
   │      └── Locks result on 2 consecutive identical matches (anti-flicker)
   │
   └── Mode B: Appliance (MediaPipe EfficientNet-Lite0)
          ├── Classifies center-cropped frame (threshold >= 0.45)
          ├── Matches label against `assets/appliance_wattage_map.json`
          └── Falls back to 1-tap quick chips (Aircon, Rice Cooker, Kettle)
   │
   ▼
[Confirmation Bottom Sheet]
   ├── Detected Name + Source Badge ("From Rating Plate" or "Visual Estimate")
   ├── Editable Wattage Field (Watts)
   ├── Optional Toggle: [ Inverter / Cycling Load (maps to PowerProfile) ]
   └── Action: [ Add to Estimator ]
```

### 4.4 Core Scanner Blueprints

#### Rating Plate Parser (`WattageParser.kt`)
```kotlin
data class ParsedWattage(
    val watts: Double,
    val source: String, // "EXACT_W", "EXACT_KW", or "CALCULATED_VA"
    val rawMatch: String
)

object WattageParser {
    private val wattRegex = Regex("""(\d{1,4}(?:,\d{3})*(?:\.\d+)?)\s*(?:W|WATTS?)\b""", RegexOption.IGNORE_CASE)
    private val kwRegex = Regex("""(\d+(?:\.\d+)?)\s*KW\b""", RegexOption.IGNORE_CASE)
    private val voltRegex = Regex("""(1[0-2]\d|2[2-4]\d)\s*(?:-\s*\d{3})?\s*V\b""", RegexOption.IGNORE_CASE)
    private val ampRegex = Regex("""(\d{1,2}(?:\.\d{1,2})?)\s*A\b""", RegexOption.IGNORE_CASE)

    fun extract(ocrText: String): ParsedWattage? {
        wattRegex.findAll(ocrText).forEach { match ->
            val value = match.groupValues[1].replace(",", "").toDoubleOrNull()
            if (value != null && value in 1.0..15000.0) {
                return ParsedWattage(value, "EXACT_W", match.value)
            }
        }
        kwRegex.find(ocrText)?.let { match ->
            val kw = match.groupValues[1].toDoubleOrNull()
            if (kw != null && kw in 0.1..15.0) {
                return ParsedWattage(kw * 1000.0, "EXACT_KW", match.value)
            }
        }
        val volts = voltRegex.find(ocrText)?.groupValues?.get(1)?.toDoubleOrNull()
        val amps = ampRegex.find(ocrText)?.groupValues?.get(1)?.toDoubleOrNull()
        if (volts != null && amps != null && amps in 0.05..60.0) {
            return ParsedWattage(
                watts = kotlin.math.round(volts * amps * 0.85),
                source = "CALCULATED_VA",
                rawMatch = "${volts.toInt()}V x ${amps}A"
            )
        }
        return null
    }
}
```

#### Local Appliance Lookup (`assets/appliance_wattage_map.json`)
```json
{
  "electric fan": { "displayName": "Electric Fan", "defaultWatts": 55, "minWatts": 25, "maxWatts": 90, "supportsInverter": true, "inverterMultiplier": 0.65 },
  "refrigerator": { "displayName": "Refrigerator", "defaultWatts": 150, "minWatts": 80, "maxWatts": 350, "supportsInverter": true, "inverterMultiplier": 0.60 },
  "microwave": { "displayName": "Microwave Oven", "defaultWatts": 1000, "minWatts": 700, "maxWatts": 1500, "supportsInverter": false, "inverterMultiplier": 1.0 },
  "washer": { "displayName": "Washing Machine", "defaultWatts": 500, "minWatts": 300, "maxWatts": 1200, "supportsInverter": true, "inverterMultiplier": 0.70 },
  "iron": { "displayName": "Flat Iron", "defaultWatts": 1000, "minWatts": 800, "maxWatts": 1800, "supportsInverter": false, "inverterMultiplier": 1.0 },
  "television": { "displayName": "Television (LED)", "defaultWatts": 75, "minWatts": 40, "maxWatts": 180, "supportsInverter": false, "inverterMultiplier": 1.0 },
  "toaster": { "displayName": "Toaster / Oven Toaster", "defaultWatts": 850, "minWatts": 600, "maxWatts": 1200, "supportsInverter": false, "inverterMultiplier": 1.0 }
}
```

#### Frame Throttling (`ThrottledAnalyzer.kt`)
Throttle `ImageAnalysis.Analyzer` to **1 frame every 500ms** (`STRATEGY_KEEP_ONLY_LATEST`) to prevent heat/battery drain on budget Android devices:
```kotlin
class ThrottledAnalyzer(
    private val intervalMs: Long = 500L,
    private val onAnalyze: (ImageProxy) -> Unit
) : ImageAnalysis.Analyzer {
    private var lastProcessedTimestamp = 0L
    override fun analyze(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastProcessedTimestamp >= intervalMs) {
            lastProcessedTimestamp = now
            onAnalyze(imageProxy)
        } else {
            imageProxy.close()
        }
    }
}
```

### 4.5 Scanner Limitations & Mitigations
* **Glare / Dark Back Panels:** Prominent **Flashlight Toggle** + centered framing reticle.
* **OCR Flicker:** Require **2 consecutive matching parses** before auto-opening the confirmation sheet.
* **Missing ImageNet Classes (Aircon, Rice Cooker):** Default to **Spec Label OCR** and provide 1-tap quick chips below the viewfinder.

---

## 5. Master Phased Execution Roadmap

1. **Phase 1 — UX Fixes, Splash Screen & UI Polish:** Implement `boostedbycaffeine` Studios splash screen, swipe-to-delete with Undo snackbar, manual hours typing, Meter Check 2-mode rollover/comparison fix, and decluttered card layout.
2. **Phase 2 — Realistic Computation & Variable Usage:** Integrate `PowerProfile`, variable daily/weekly schedule support, late-2026 PH utility presets, MERALCO tier scaling, True Rate helper, fixed `isHighDraw` logic, and JUnit verification tests.
3. **Phase 3 — Offline Scanner MVP (Label OCR):** Add CameraX preview, torch toggle, `ThrottledAnalyzer`, ML Kit Text Recognition v2, `WattageParser`, and confirmation sheet wired to `AddApplianceSheet`.
4. **Phase 4 — Visual Classifier & DOE QR:** Bundle `efficientnet_lite0.tflite` with MediaPipe Tasks Vision + `appliance_wattage_map.json`, and enable ML Kit Barcode Scanning for DOE PELP yellow energy label QR codes.